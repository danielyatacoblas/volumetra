package io.github.danielyatacoblas.volumetra.inference

import android.content.Context
import android.util.Log
import com.google.ai.edge.litert.Accelerator as LiteRtAccelerator
import com.google.ai.edge.litert.BuiltinNpuAcceleratorProvider
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.TensorBuffer
import io.github.danielyatacoblas.volumetra.imaging.PreprocessResult

/**
 * LiteRT `CompiledModel` engine with an explicit NPU → GPU → CPU chain.
 *
 * Before each NPU/GPU attempt the engine checks `Environment.getAvailableAccelerators()`, so a
 * missing accelerator is reported as a failed attempt instead of LiteRT quietly running on CPU.
 * [activeAccelerator] is what was compiled for, not only what was requested.
 *
 * Not thread-safe: call [detect] from a single inference thread.
 */
class LiteRtEngine private constructor(
    override val spec: ModelSpec,
    private val environment: Environment,
    private val model: CompiledModel,
    override val activeAccelerator: Accelerator,
    override val attempts: List<Attempt>
) : InferenceEngine {

    private val inputBuffers: List<TensorBuffer> = model.createInputBuffers()
    private val outputBuffers: List<TensorBuffer> = model.createOutputBuffers()
    private val yoloxDecoder: YoloxDecoder? =
        if (spec.outputType == OutputType.YOLOX_RAW) YoloxDecoder(spec.inputSize, spec.numClasses) else null

    /** Native time of the last `run`, as LiteRT reports it. */
    val lastNativeInferenceNanos: Long get() = model.lastNativeInferenceDurationNanoseconds

    override fun warmup(iterations: Int) {
        repeat(iterations) { model.run(inputBuffers, outputBuffers) }
    }

    override fun detect(input: PreprocessResult): List<Detection> {
        writeInput(input)
        model.run(inputBuffers, outputBuffers)
        return when (spec.outputType) {
            OutputType.SSD_POSTPROCESSED -> decodeSsd(input)
            OutputType.YOLOX_RAW -> decodeYolox(input)
        }
    }

    private fun writeInput(input: PreprocessResult) {
        val buffer = inputBuffers.first()
        val floats = input.floats
        val bytes = input.bytes
        when {
            floats != null -> buffer.writeFloat(floats)
            bytes != null -> buffer.writeInt8(bytes)
            else -> error("PreprocessResult has no data")
        }
    }

    private fun decodeSsd(input: PreprocessResult): List<Detection> {
        val outputs = outputBuffers.map { it.readFloat() }
        val count = outputs.firstOrNull { it.size == 1 } ?: floatArrayOf(0f)
        val boxes = outputs.maxByOrNull { it.size } ?: return emptyList()
        val perBox = outputs.filter { it !== boxes && it !== count && it.size * BOX_COORDS == boxes.size }
        if (perBox.size < 2) return emptyList()
        // Classes are integral; scores are fractions in 0..1.
        val classes = perBox.firstOrNull { arr -> arr.all { it == kotlin.math.floor(it) } } ?: perBox[0]
        val scores = perBox.first { it !== classes }
        val raw = SsdOutputDecoder.decode(
            boxes = boxes,
            classes = classes,
            scores = scores,
            count = count[0].toInt(),
            scoreThreshold = spec.scoreThreshold,
            transform = input.transform,
            labels = spec.labels
        )
        return Nms.run(raw)
    }

    private fun decodeYolox(input: PreprocessResult): List<Detection> {
        val decoder = yoloxDecoder ?: return emptyList()
        val raw = decoder.decode(outputBuffers.first().readFloat(), spec.scoreThreshold, input.transform, spec.labels)
        return Nms.run(raw)
    }

    override fun close() {
        (inputBuffers + outputBuffers).forEach { it.close() }
        model.close()
        environment.close()
    }

    /** Builds engines; one environment and model per engine. */
    class Factory(private val context: Context) : InferenceEngineFactory {
        override fun create(spec: ModelSpec, forced: Accelerator?): InferenceEngine {
            val chain = AcceleratorChain()
            val result = chain.select(forced) { accelerator -> open(spec, accelerator) }
            val (environment, model) = result.backend
            Log.i(TAG, "LiteRT ${spec.assetPath} on ${result.accelerator}; attempts=${result.attempts}")
            return LiteRtEngine(spec, environment, model, result.accelerator, result.attempts)
        }

        private fun open(spec: ModelSpec, accelerator: Accelerator): Pair<Environment, CompiledModel> {
            val environment = when (accelerator) {
                Accelerator.NPU -> {
                    val provider = BuiltinNpuAcceleratorProvider(context)
                    check(provider.isDeviceSupported()) { "SoC sin runtime NPU de LiteRT" }
                    check(provider.isLibraryReady()) { "Runtime NPU no instalado en el equipo" }
                    Environment.create(context, provider)
                }

                else -> Environment.create(context)
            }
            try {
                val wanted = when (accelerator) {
                    Accelerator.NPU -> LiteRtAccelerator.NPU
                    Accelerator.GPU -> LiteRtAccelerator.GPU
                    Accelerator.CPU -> LiteRtAccelerator.CPU
                }
                if (accelerator != Accelerator.CPU) {
                    val available = environment.getAvailableAccelerators()
                    check(wanted in available) { "$accelerator no disponible (LiteRT ofrece $available)" }
                }
                val options = CompiledModel.Options(wanted)
                val model = CompiledModel.create(context.assets, spec.assetPath, options, environment)
                return environment to model
            } catch (e: Exception) {
                environment.close()
                throw e
            }
        }
    }

    private companion object {
        const val TAG = "LiteRtEngine"
        const val BOX_COORDS = 4
    }
}
