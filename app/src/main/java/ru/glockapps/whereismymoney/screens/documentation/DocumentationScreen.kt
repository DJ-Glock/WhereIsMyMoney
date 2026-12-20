package ru.glockapps.whereismymoney.screens.documentation

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.glockapps.whereismymoney.R.string as AppText
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import java.io.IOException
import kotlin.math.roundToInt

private const val REPOSITORY_ROOT = "https://github.com/DJ-Glock/WhereIsMyMoney/blob/HEAD/"

@Composable
fun HelpScreen() = DocumentationScreen(AppText.help, "USERGUIDE")

@Composable
fun CreditsScreen() = DocumentationScreen(AppText.credits, "README")

private data class Document(val body: String, val path: String, val translations: Set<String>)

@Composable
private fun DocumentationScreen(@StringRes title: Int, name: String) {
    val context = LocalContext.current
    val language = stringResource(AppText.app_language)
    Column(modifier = Modifier.fillMaxSize()) {
        BasicToolbar(title = title)
        key(name, language) {
            var path by rememberSaveable { mutableStateOf("$name.$language.md") }
            key(path) {
                val result by produceState<Result<Document>?>(null, context, path) {
                    value = withContext(Dispatchers.IO) {
                        try {
                            val assets = context.assets
                            val translations = assets.list("documentation").orEmpty()
                                .filter { it.startsWith("$name.") && it.endsWith(".html") }
                                .mapTo(mutableSetOf()) { it.removeSuffix(".html") + ".md" }
                            val selected = if (path in translations) path else "$name.md"
                            val file = selected.removeSuffix(".md") + ".html"
                            val body = assets.open("documentation/$file").bufferedReader().use { it.readText() }
                            Result.success(Document(body, selected, translations))
                        } catch (error: IOException) {
                            Result.failure(error)
                        }
                    }
                }
                val document = result
                Box(Modifier.weight(1f).fillMaxSize()) {
                    when {
                        document == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        document.isFailure -> Text(
                            text = stringResource(AppText.documentation_load_error),
                            modifier = Modifier.align(Alignment.Center).padding(16.dp),
                        )
                        else -> DocumentView(document.getOrThrow()) { path = it }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DocumentView(document: Document, onTranslation: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val textZoom = (LocalConfiguration.current.fontScale * 100).roundToInt()
    val baseUrl = REPOSITORY_ROOT + document.path
    val language = document.path.removeSuffix(".md").substringAfter('.', "en")
    val html = """
        <!doctype html>
        <html lang="$language">
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width, initial-scale=1">
          <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
          <style>
            body {
              margin: 0;
              padding: 16px 16px 24px;
              color: ${colors.onSurface.cssColor()};
              background: ${colors.surface.cssColor()};
              font-family: sans-serif;
              line-height: 1.55;
              overflow-wrap: anywhere;
            }
            h1, h2, h3 { line-height: 1.25; }
            h1 { font-size: 1.5em; margin-top: 0; }
            h2 { font-size: 1.25em; }
            h3 { font-size: 1.1em; }
            a { color: ${colors.primary.cssColor()}; }
            table { width: 100%; border-collapse: collapse; }
            th, td { padding: 8px; border: 1px solid ${colors.outlineVariant.cssColor()}; vertical-align: top; }
            th { text-align: start; background: ${colors.surfaceContainer.cssColor()}; }
            hr { border: 0; border-top: 1px solid ${colors.outlineVariant.cssColor()}; margin: 24px 0; }
          </style>
        </head>
        <body>${document.body}</body>
        </html>
    """.trimIndent()

    key(html, baseUrl, textZoom) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(colors.surface.toArgb())
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.blockNetworkLoads = true
                    settings.textZoom = textZoom
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val url = request.url
                            if (!request.isForMainFrame || url.scheme !in setOf("https", "http")) return true
                            if (url.fragment != null && url.buildUpon().fragment(null).build() == Uri.parse(baseUrl)) {
                                return false
                            }
                            val path = url.lastPathSegment
                            if (path != null && path in document.translations && url.toString() == REPOSITORY_ROOT + path) {
                                onTranslation(path)
                            } else if (request.hasGesture()) {
                                // A device may have no browser installed.
                                runCatching { uriHandler.openUri(url.toString()) }
                            }
                            return true
                        }
                    }
                    loadDataWithBaseURL(baseUrl, html, "text/html", "UTF-8", null)
                }
            },
            onRelease = { it.destroy() },
        )
    }
}

private fun Color.cssColor(): String = "#" + (toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')
