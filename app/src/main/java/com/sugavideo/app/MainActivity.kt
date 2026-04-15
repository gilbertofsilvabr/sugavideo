package com.sugavideo.app

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.sugavideo.app.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupClickListeners()
        handleSharedIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        intent?.let { handleSharedIntent(it) }
    }

    private fun setupClickListeners() {
        // Botão Colar
        binding.btnPaste.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = clipboard.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val text = clip.getItemAt(0).coerceToText(this).toString()
                if (text.contains("instagram.com")) {
                    binding.etUrl.setText(text)
                    binding.etUrl.setSelection(text.length)
                } else {
                    Toast.makeText(this, "A área de transferência não contém um link do Instagram", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Área de transferência vazia", Toast.LENGTH_SHORT).show()
            }
        }

        // Botão Baixar
        binding.btnDownload.setOnClickListener {
            val url = binding.etUrl.text.toString().trim()
            if (url.isEmpty()) {
                Toast.makeText(this, "Cole o link do Instagram primeiro", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!url.contains("instagram.com")) {
                Toast.makeText(this, "Link inválido. Use um link do Instagram", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startDownload(url)
        }
    }

    private fun handleSharedIntent(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            if (sharedText.contains("instagram.com")) {
                binding.etUrl.setText(sharedText)
                startDownload(sharedText)
            }
        }
    }

    private fun startDownload(url: String) {
        // Desabilita botões durante o download
        binding.btnDownload.isEnabled = false
        binding.btnPaste.isEnabled = false

        // Mostra card de status
        binding.cardStatus.visibility = View.VISIBLE
        binding.progressBar.isIndeterminate = true
        binding.tvProgress.text = ""

        lifecycleScope.launch {
            try {
                // Passo 1: Extrair URL do vídeo
                updateStatus("🔍 Analisando link...")
                val videoUrl = withContext(Dispatchers.IO) {
                    InstagramExtractor.extractVideoUrl(url)
                }

                // Passo 2: Baixar vídeo
                updateStatus("⬇️ Baixando vídeo...")
                binding.progressBar.isIndeterminate = false

                val savedPath = withContext(Dispatchers.IO) {
                    VideoDownloader.download(
                        context = this@MainActivity,
                        videoUrl = videoUrl,
                        onProgress = { progress, downloaded ->
                            runOnUiThread {
                                if (progress >= 0) {
                                    binding.progressBar.progress = progress
                                    binding.tvProgress.text = "$downloaded  •  $progress%"
                                } else {
                                    binding.tvProgress.text = downloaded
                                }
                            }
                        }
                    )
                }

                // Sucesso
                binding.cardStatus.visibility = View.GONE
                binding.etUrl.text?.clear()

                Toast.makeText(
                    this@MainActivity,
                    "✅ Vídeo salvo!\n$savedPath",
                    Toast.LENGTH_LONG
                ).show()

            } catch (e: Exception) {
                binding.cardStatus.visibility = View.GONE
                Toast.makeText(
                    this@MainActivity,
                    "❌ Erro: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                binding.btnDownload.isEnabled = true
                binding.btnPaste.isEnabled = true
            }
        }
    }

    private fun updateStatus(message: String) {
        binding.tvStatus.text = message
    }
}
