package com.aliveplay.tv.domain.error

import androidx.media3.common.PlaybackException

enum class ErrorCategory {
    STORAGE, PERMISSION, UNSUPPORTED_CODEC, DECODER, NETWORK, AUTHENTICATION,
    DATABASE, FILE_MISSING, CORRUPTED_MEDIA, SUBTITLE, AUDIO, UNKNOWN
}

/** What the user sees: title, plain explanation, what to try, and whether Retry makes sense. */
data class ErrorInfo(
    val category: ErrorCategory,
    val title: String,
    val explanation: String,
    val suggestion: String,
    val canRetry: Boolean,
    /** Transient errors may be retried automatically a limited number of times. */
    val transient: Boolean = false,
)

object ErrorMapper {
    fun map(code: Int, httpStatus: Int? = null): ErrorInfo {
        if (httpStatus == 401 || httpStatus == 403) return ErrorInfo(
            ErrorCategory.AUTHENTICATION, "Login rejected",
            "The server refused your username or password.",
            "Edit the saved connection and check the credentials.", canRetry = false,
        )
        if (httpStatus == 404) return ErrorInfo(
            ErrorCategory.FILE_MISSING, "File not found on the server",
            "The server says this file does not exist any more.",
            "Refresh the folder listing and pick the file again.", canRetry = false,
        )
        return when (code) {
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> ErrorInfo(
                ErrorCategory.DECODER, "Decoder could not start",
                "The video or audio decoder failed to initialize on this device.",
                "Try again, or switch the decoder preference in Settings > Decoder.", canRetry = true,
            )
            PlaybackException.ERROR_CODE_DECODING_FAILED -> ErrorInfo(
                ErrorCategory.DECODER, "Decoder failed during playback",
                "The decoder stopped while playing this file.",
                "Try again. If it repeats, switch the decoder preference in Settings > Decoder.", canRetry = true,
            )
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES -> ErrorInfo(
                ErrorCategory.UNSUPPORTED_CODEC, "Format not supported",
                "This device has no decoder that can play this video or audio format at this size.",
                "See Settings > Decoder > Codec report for what this device supports.", canRetry = false,
            )
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> ErrorInfo(
                ErrorCategory.UNSUPPORTED_CODEC, "File type not supported",
                "The built-in player cannot read this container (for example AVI or WMV).",
                "Convert the file to MP4 or MKV, or use a player with FFmpeg support.", canRetry = false,
            )
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> ErrorInfo(
                ErrorCategory.CORRUPTED_MEDIA, "File looks corrupted",
                "The file is damaged or incomplete.",
                "Copy the file again from its source.", canRetry = false,
            )
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> ErrorInfo(
                ErrorCategory.FILE_MISSING, "File not found",
                "The file is missing, or its storage (USB drive or SD card) was disconnected.",
                "Reconnect the storage and retry.", canRetry = true,
            )
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> ErrorInfo(
                ErrorCategory.PERMISSION, "Access denied",
                "Alive Play no longer has permission to read this file.",
                "Allow video access again, or re-add the folder in Folders.", canRetry = false,
            )
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> ErrorInfo(
                ErrorCategory.NETWORK, "Connection lost",
                "The network connection failed or timed out.",
                "Check your network and retry.", canRetry = true, transient = true,
            )
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> ErrorInfo(
                ErrorCategory.NETWORK, "Server error",
                "The server could not deliver this file.",
                "Check the address and try again later.", canRetry = true,
            )
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> ErrorInfo(
                ErrorCategory.STORAGE, "Read error",
                "Reading the file failed. The storage may have been disconnected.",
                "Reconnect the storage and retry.", canRetry = true, transient = true,
            )
            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED -> ErrorInfo(
                ErrorCategory.AUDIO, "Audio output failed",
                "The TV or audio device did not accept the sound output.",
                "Check your TV, receiver or Bluetooth audio device and retry.", canRetry = true, transient = true,
            )
            else -> ErrorInfo(
                ErrorCategory.UNKNOWN, "Playback failed",
                "An unexpected playback error occurred.",
                "Try again. Details are in Settings > Developer > Debug log.", canRetry = true,
            )
        }
    }
}

/** Bounded automatic retry with growing delay, so a failing source can never loop forever. */
class RecoveryPolicy(private val maxAttempts: Int = 2) {
    var attempts = 0
        private set

    fun shouldAutoRetry(info: ErrorInfo): Boolean = info.transient && info.canRetry && attempts < maxAttempts

    /** Registers an attempt and returns the delay (ms) to wait before retrying. */
    fun onAttempt(): Long {
        attempts++
        return 1500L * attempts
    }

    /** Call after playback has been stable for a while. */
    fun onStable() {
        attempts = 0
    }
}
