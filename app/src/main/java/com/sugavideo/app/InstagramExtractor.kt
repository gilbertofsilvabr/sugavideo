package com.sugavideo.app

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * Extrai a URL do vídeo de um post do Instagram.
 * Estratégias:
 *  1. Tenta extrair via meta tag og:video
 *  2. Tenta extrair do JSON embutido na página (__additionalDataLoaded / window._sharedData)
 *  3. Tenta endpoint de API legado
 */
object InstagramExtractor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // Headers que imitam um browser para evitar bloqueio
    private val BROWSER_HEADERS = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/120.0.0.0 Safari/537.36",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "pt-BR,pt;q=0.9,en;q=0.8",
        "Accept-Encoding" to "gzip, deflate",
        "Upgrade-Insecure-Requests" to "1",
        "Sec-Fetch-Dest" to "document",
        "Sec-Fetch-Mode" to "navigate",
        "Sec-Fetch-Site" to "none"
    )

    /**
     * Extrai a URL de download do vídeo.
     * @param instagramUrl URL do post do Instagram
     * @return URL do vídeo em MP4
     * @throws Exception se não conseguir extrair
     */
    fun extractVideoUrl(instagramUrl: String): String {
        val normalizedUrl = normalizeUrl(instagramUrl)

        // Estratégia 1: og:video meta tag
        val html = fetchPage(normalizedUrl)

        val ogVideo = extractOgVideo(html)
        if (ogVideo.isNotEmpty()) return ogVideo

        // Estratégia 2: JSON embutido na página
        val jsonVideo = extractFromEmbeddedJson(html)
        if (jsonVideo.isNotEmpty()) return jsonVideo

        // Estratégia 3: API endpoint com ?__a=1
        val apiUrl = "${normalizedUrl.trimEnd('/')}/?__a=1&__d=dis"
        val apiVideo = extractFromApi(apiUrl)
        if (apiVideo.isNotEmpty()) return apiVideo

        throw Exception("Não foi possível extrair o vídeo. Verifique se:\n• O link está correto\n• O post é público\n• O post contém um vídeo")
    }

    private fun normalizeUrl(url: String): String {
        var normalized = url.trim()
        // Remove parâmetros de query desnecessários mas mantém o caminho
        if (!normalized.startsWith("http")) {
            normalized = "https://$normalized"
        }
        // Garante que é instagram.com
        if (!normalized.contains("instagram.com")) {
            throw Exception("Link inválido. Use um link do Instagram (instagram.com)")
        }
        // Remove trailing slash extra e adiciona um
        normalized = normalized.split("?")[0].trimEnd('/') + "/"
        return normalized
    }

    private fun fetchPage(url: String): String {
        val requestBuilder = Request.Builder().url(url)
        BROWSER_HEADERS.forEach { (key, value) -> requestBuilder.addHeader(key, value) }

        val response = client.newCall(requestBuilder.build()).execute()
        if (!response.isSuccessful) {
            throw Exception("Erro ao acessar Instagram: HTTP ${response.code}")
        }
        return response.body?.string() ?: throw Exception("Resposta vazia do Instagram")
    }

    private fun extractOgVideo(html: String): String {
        // <meta property="og:video" content="https://..." />
        val pattern = Pattern.compile(
            """<meta[^>]+property=["']og:video["'][^>]+content=["']([^"']+)["']""",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = pattern.matcher(html)
        if (matcher.find()) {
            return unescapeHtml(matcher.group(1) ?: "")
        }

        // Formato alternativo: content vem antes de property
        val pattern2 = Pattern.compile(
            """<meta[^>]+content=["']([^"']*\.mp4[^"']*)["'][^>]+property=["']og:video""",
            Pattern.CASE_INSENSITIVE
        )
        val matcher2 = pattern2.matcher(html)
        if (matcher2.find()) {
            return unescapeHtml(matcher2.group(1) ?: "")
        }

        return ""
    }

    private fun extractFromEmbeddedJson(html: String): String {
        // Tenta encontrar video_url em JSON embutido
        val patterns = listOf(
            """"video_url":"([^"]+)"""",
            """"playback_url":"([^"]+)"""",
            """"video_versions":\[.*?"url":"([^"]+)""""
        )

        for (patternStr in patterns) {
            val pattern = Pattern.compile(patternStr, Pattern.DOTALL)
            val matcher = pattern.matcher(html)
            if (matcher.find()) {
                val url = matcher.group(1)?.replace("\\/", "/") ?: continue
                if (url.contains(".mp4") || url.contains("video")) {
                    return unescapeHtml(url)
                }
            }
        }

        return ""
    }

    private fun extractFromApi(apiUrl: String): String {
        return try {
            val html = fetchPage(apiUrl)
            val json = JSONObject(html)

            // Estrutura: items[0].video_versions[0].url
            val items = json.optJSONArray("items")
            if (items != null && items.length() > 0) {
                val item = items.getJSONObject(0)
                val videoVersions = item.optJSONArray("video_versions")
                if (videoVersions != null && videoVersions.length() > 0) {
                    return videoVersions.getJSONObject(0).optString("url", "")
                }
            }

            // Estrutura alternativa: graphql.shortcode_media.video_url
            val graphql = json.optJSONObject("graphql")
            val media = graphql?.optJSONObject("shortcode_media")
            media?.optString("video_url", "") ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    private fun unescapeHtml(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("\\/", "/")
    }
}
