package com.ss2ux.audioconverter

import android.util.Log
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode

/**
 * FFmpeg 호출을 격리해서 MainActivity 클래스 로딩 시점에
 * 네이티브 라이브러리가 강제 로드되지 않도록 함.
 */
object FfmpegHelper {
    private const val TAG = "FfmpegHelper"

    /**
     * @return true if conversion succeeded
     */
    fun convertToMp3(inputPath: String, outputPath: String): Boolean {
        return try {
            // 320kbps CBR, 44.1kHz, stereo
            val cmd = "-y -i \"$inputPath\" -codec:a libmp3lame -b:a 320k -ar 44100 -ac 2 \"$outputPath\""
            val session = FFmpegKit.execute(cmd)
            val success = ReturnCode.isSuccess(session.returnCode)
            if (!success) {
                Log.e(TAG, "FFmpeg failed: ${session.returnCode} / ${session.failStackTrace}")
            }
            success
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "Native library load failed", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "FFmpeg exception", e)
            false
        }
    }
}
