package io.github.danielyatacoblas.volumetra.ui

import android.app.Application
import android.graphics.Bitmap
import android.opengl.GLSurfaceView
import android.util.Size
import android.widget.Toast
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.danielyatacoblas.volumetra.R
import io.github.danielyatacoblas.volumetra.feature.measure.ui.MeasureActions
import io.github.danielyatacoblas.volumetra.feature.measure.ui.MeasureScreen
import io.github.danielyatacoblas.volumetra.frames.ArCoreFrameSource
import io.github.danielyatacoblas.volumetra.frames.CameraXFrameSource
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import io.github.danielyatacoblas.volumetra.inference.Accelerator
import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions

/** Measure screen for one source kind, with the matching camera preview. */
@Composable
fun MeasureRoute(kind: FrameSourceKind, onSaved: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val vm: MeasureViewModel = viewModel(key = kind.name) { MeasureViewModel(app, kind) }
    val state by vm.state.collectAsState()
    val forced by vm.forcedAccelerator.collectAsState()
    val sessionFile = stringResource(R.string.export_session_file)

    val actions = remember(vm) {
        object : MeasureActions {
            override fun onSave() = vm.save(onSaved)
            override fun onFreeze(frozen: Boolean) = vm.pipeline.setFrozen(frozen)
            override fun onReset() = vm.pipeline.reset()
            override fun onManualResult(dimensions: BoxDimensions) = vm.pipeline.setManualResult(dimensions)
            override fun onForceAccelerator(accelerator: Accelerator?) = vm.forceAccelerator(accelerator)
            override fun onDivisorChange(divisor: Int) = vm.pipeline.setDivisor(divisor)

            override fun onExportSession() {
                Exports.share(
                    context,
                    app.cacheDir.resolve("exports").apply {
                        mkdirs()
                    },
                    sessionFile,
                    vm.sessionCsv()
                )
            }
        }
    }

    MeasureScreen(state = state, forcedAccelerator = forced, actions = actions) {
        when {
            vm.arSource != null -> ArPreview(vm.arSource)
            vm.cameraXSource != null -> CameraXPreview(vm)
            vm.synthetic != null -> SyntheticPreview(vm)
        }
    }
}

@Composable
private fun ArPreview(source: ArCoreFrameSource) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    val resources = LocalResources.current
    val view = remember {
        GLSurfaceView(context).apply {
            preserveEGLContextOnPause = true
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            setRenderer(source)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching {
                    source.open()
                    source.resume()
                    view.onResume()
                }.onFailure {
                    Toast.makeText(context, resources.getString(R.string.arcore_error, it.message), Toast.LENGTH_LONG)
                        .show()
                }

                Lifecycle.Event.ON_PAUSE -> {
                    view.onPause()
                    source.pause()
                }

                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
}

@Composable
private fun CameraXPreview(vm: MeasureViewModel) {
    val source: CameraXFrameSource = vm.cameraXSource ?: return
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val policy by vm.policy.collectAsState()
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    LaunchedEffect(policy.resolution) {
        source.bind(owner, previewView.surfaceProvider, Size(policy.resolution.width, policy.resolution.height))
    }
    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
}

@Composable
private fun SyntheticPreview(vm: MeasureViewModel) {
    val demo = vm.synthetic ?: return
    val frame by demo.preview.collectAsState()
    val f = frame ?: return
    val bitmap = remember(f) { Bitmap.createBitmap(f.argb, f.width, f.height, Bitmap.Config.ARGB_8888).asImageBitmap() }
    // The synthetic image has the view's aspect ratio region mapped 1:1 (imageToView = identity), so stretch it.
    Image(
        bitmap,
        contentDescription = stringResource(R.string.synthetic_scene),
        contentScale = ContentScale.FillBounds,
        modifier = Modifier.fillMaxSize()
    )
}
