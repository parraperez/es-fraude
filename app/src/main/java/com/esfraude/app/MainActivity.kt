package com.esfraude.app

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.esfraude.app.analyzer.AnalysisResult
import com.esfraude.app.analyzer.FraudAnalyzer
import com.esfraude.app.analyzer.RiskLevel
import com.esfraude.app.analyzer.SignalKind
import com.esfraude.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var lastResult: AnalysisResult? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        binding.btnAnalyze.setOnClickListener { analyzeCurrent() }
        binding.btnPaste.setOnClickListener { pasteFromClipboard() }
        binding.btnExample.setOnClickListener {
            binding.messageInput.setText(R.string.example_message)
            analyzeCurrent()
        }
        binding.btnClear.setOnClickListener {
            binding.messageInput.setText("")
            binding.resultCard.visibility = View.GONE
            lastResult = null
        }
        binding.btnShare.setOnClickListener { shareResult() }

        val donationUrl = getString(R.string.donation_url).trim()
        if (donationUrl.isEmpty()) {
            binding.donateCard.visibility = View.GONE
        } else {
            binding.btnDonate.setOnClickListener { openUrl(donationUrl) }
        }

        if (savedInstanceState?.getBoolean(KEY_ANALYZED) == true) {
            // El texto del EditText se restaura solo; volvemos a mostrar el resultado.
            binding.messageInput.post { analyzeCurrent(scroll = false) }
        } else {
            handleIncomingIntent(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_ANALYZED, lastResult != null)
    }

    /** Texto recibido con "Compartir" o con el menú de selección de texto. */
    private fun handleIncomingIntent(intent: Intent?) {
        val text: CharSequence? = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            else -> null
        }
        if (!text.isNullOrBlank()) {
            binding.messageInput.setText(text)
            analyzeCurrent()
        }
    }

    private fun pasteFromClipboard() {
        val clipboard = getSystemService(ClipboardManager::class.java)
        val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)
        if (text.isNullOrBlank()) {
            Toast.makeText(this, R.string.clipboard_empty, Toast.LENGTH_SHORT).show()
        } else {
            binding.messageInput.setText(text)
            analyzeCurrent()
        }
    }

    private fun analyzeCurrent(scroll: Boolean = true) {
        val text = binding.messageInput.text?.toString().orEmpty()
        if (text.isBlank()) {
            Toast.makeText(this, R.string.empty_input, Toast.LENGTH_SHORT).show()
            return
        }
        hideKeyboard()
        val result = FraudAnalyzer.analyze(text)
        lastResult = result
        showResult(result)
        if (scroll) binding.scroll.post { binding.scroll.smoothScrollTo(0, binding.resultCard.top) }
    }

    private fun showResult(r: AnalysisResult) {
        val color = ContextCompat.getColor(
            this,
            when (r.level) {
                RiskLevel.BAJO -> R.color.risk_low
                RiskLevel.MEDIO -> R.color.risk_medium
                RiskLevel.ALTO -> R.color.risk_high
                RiskLevel.MUY_ALTO -> R.color.risk_very_high
            }
        )
        with(binding) {
            resultCard.visibility = View.VISIBLE
            resultCard.strokeColor = color
            resultCard.strokeWidth = (2 * resources.displayMetrics.density).toInt()

            resultPercent.text = "${r.probability}%"
            resultPercent.setTextColor(color)
            resultLevel.text = r.level.label
            resultLevel.setTextColor(color)
            resultProgress.setIndicatorColor(color)
            resultProgress.setProgressCompat(r.probability, true)

            resultCategories.visibility = if (r.categories.isEmpty()) View.GONE else View.VISIBLE
            resultCategories.text = getString(R.string.categories_fmt, r.categories.joinToString(", "))

            resultSignals.text = if (r.signals.isEmpty()) {
                getString(R.string.no_signals)
            } else {
                r.signals.joinToString("\n") { s ->
                    val icon = when (s.kind) {
                        SignalKind.RISK -> if (s.weight >= 0.4) "🔴" else if (s.weight >= 0.2) "🟠" else "🟡"
                        SignalKind.INFO -> "ℹ️"
                        SignalKind.POSITIVE -> "🟢"
                    }
                    "$icon ${s.description}"
                }
            }

            val hasUrls = r.urls.isNotEmpty()
            urlsTitle.visibility = if (hasUrls) View.VISIBLE else View.GONE
            resultUrls.visibility = if (hasUrls) View.VISIBLE else View.GONE
            // Se muestran "desactivados" (hxxp) para que no sean clicables por accidente.
            resultUrls.text = r.urls.joinToString("\n") { "• " + it.replaceFirst("http", "hxxp") }

            resultRecommendations.text = r.recommendations.joinToString("\n") { "✅ $it" }
        }
    }

    private fun shareResult() {
        val r = lastResult ?: return
        val message = binding.messageInput.text?.toString().orEmpty()
        val text = getString(R.string.share_result_fmt, r.probability, r.level.label, message)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, getString(R.string.share_result)))
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
        }
    }

    private fun hideKeyboard() {
        getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(binding.messageInput.windowToken, 0)
        binding.messageInput.clearFocus()
    }

    private companion object {
        const val KEY_ANALYZED = "analyzed"
    }
}
