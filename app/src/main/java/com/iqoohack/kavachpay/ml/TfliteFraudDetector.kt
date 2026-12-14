package com.iqoohack.kavachpay.ml

import android.content.Context
import com.iqoohack.kavachpay.domain.UpiPayload
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

class TfliteFraudDetector(context: Context) {

    private val interpreter: Interpreter? = try {
        val afd = context.assets.openFd("upi_fraud_model.tflite")
        FileInputStream(afd.fileDescriptor).use { fis ->
            val mapped = fis.channel.map(
                FileChannel.MapMode.READ_ONLY,
                afd.startOffset,
                afd.declaredLength
            )
            Interpreter(mapped, Interpreter.Options().apply { setNumThreads(2) })
        }
    } catch (_: Exception) {
        null
    }

    fun predictFraudProbability(payload: UpiPayload): Float {
        val interp = interpreter ?: return 0f
        val features = FeatureExtractor.extract(payload)
        val inputBuffer = ByteBuffer.allocateDirect(4 * features.size).order(ByteOrder.nativeOrder())
        features.forEach { inputBuffer.putFloat(it) }
        inputBuffer.rewind()

        val output = Array(1) { FloatArray(1) }
        interp.run(inputBuffer, output)
        return output[0][0].coerceIn(0f, 1f)
    }

    fun close() {
        interpreter?.close()
    }
}
