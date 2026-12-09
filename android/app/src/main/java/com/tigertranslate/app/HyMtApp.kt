package com.tigertranslate.app

import android.app.Application
import com.tigertranslate.app.device.SocDetector
import com.tigertranslate.app.device.SocInfo
import com.tigertranslate.app.engine.InferenceEngine
import com.tigertranslate.app.engine.LlamaEngine

class HyMtApp : Application() {
    val soc: SocInfo by lazy { SocDetector.detect() }

    /** ggml backend names registered at startup ("CPU" plus any optional OpenCL/Hexagon libs). */
    val backends: List<String> by lazy { LlamaEngine.initBackends(this) }

    val engine: InferenceEngine by lazy { backends; LlamaEngine.create() }

    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
    }
}
