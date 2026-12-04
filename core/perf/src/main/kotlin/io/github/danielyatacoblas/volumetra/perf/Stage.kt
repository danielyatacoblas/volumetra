package io.github.danielyatacoblas.volumetra.perf

/** Pipeline stages measured per frame; [traceName] is the Perfetto/systrace section name. */
enum class Stage(val traceName: String) {
    CAPTURE("vol:capture"),
    YUV("vol:yuv"),
    PRE("vol:pre"),
    INFER("vol:infer"),
    POST("vol:post"),
    DEPTH("vol:depth"),
    RENDER("vol:render")
}
