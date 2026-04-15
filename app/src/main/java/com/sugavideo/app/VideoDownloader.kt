package com.sugavideo.app

import android.content.Context
import android.os.Build
import android.os.Environment
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Realiza o download do vídeo e salva em .mp4
 */
object VideoDownloader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Baixa o vídeo da URL fornecida.
     * @param context Context Android
     * @param videoUrl URL do vídeo MP4
     * @param onProgress Callback com progresso (0–100) e bytes baixados
     * @return Caminho do arquivo salvo
     */
    fun download(
        context: Context,
        videoUrl: String,
        onProgress: (progress: Int, downloaded: String) -> Unit
    ): String {
        val outputFile = createOutputFile()

        val request = Request.Builder()
            .url(videoUrl)
            .addHeader(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36"
            )
            .build()

        val response = client.newCall(request).execute()

        if (!response.isSuccessful) {
            throw Exception("Erro no download: HTTP ${response.code}")
        }

        val body = response.body ?: throw Exception("Resposta vazia ao baixar vídeo")
        val contentLength = body.contentLength()

        FileOutputStream(outputFile).use { fos ->
            body.byteStream().use { inputStream ->
                val buffer = ByteArray(8 * 1024)
                var bytesDownloaded = 0L
                var bytesRead: Int

                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    fos.write(buffer, 0, bytesRead)
                    bytesDownloaded += bytesRead

                    val progress = if (contentLength > 0) {
                        (bytesDownloaded * 100 / contentLength).toInt()
                    } else {
                        -1
                    }

                    val downloadedStr = formatBytes(bytesDownloaded)
                    val totalStr = if (contentLength > 0) " / ${formatBytes(contentLength)}" else ""

                    onProgress(progress, "$downloadedStr$totalStr")
                }
            }
        }

        return outputFile.absolutePath
    }

    private fun createOutputFile(): File {
        val downloadsDir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "SugaVideo"
            )
        } else {
            File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "SugaVideo"
            )
        }

        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs()
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        return File(downloadsDir, "suga_$timestamp.mp4")
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024 -> String.format("%.1f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
