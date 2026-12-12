package shree.office

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import shree.office.data.DocumentRepository
import shree.office.ui.screens.EditorScreen
import shree.office.ui.screens.HomeScreen
import shree.office.ui.theme.GlossyTheme
import java.io.File
import java.util.*

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = DocumentRepository(applicationContext)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
        }

        setContent {
            var activeFile by remember { mutableStateOf<File?>(null) }
            var documents by remember { mutableStateOf(repository.getAllDocuments()) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(GlossyTheme.AmoledBlack)
                    .systemBarsPadding()
            ) {
                AnimatedContent(
                    targetState = activeFile,
                    transitionSpec = {
                        (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + slideInHorizontally { it / 4 })
                            .togetherWith(fadeOut(spring(stiffness = Spring.StiffnessMediumLow)))
                    },
                    label = "root_navigation"
                ) { targetFile ->
                    if (targetFile == null) {
                        HomeScreen(
                            files = documents,
                            onOpenFile = { activeFile = it },
                            onCreateNew = { title ->
                                val created = repository.createDocument(title)
                                documents = repository.getAllDocuments()
                                activeFile = created
                            },
                            onDeleteFile = { target ->
                                repository.deleteDocument(target)
                                documents = repository.getAllDocuments()
                            }
                        )
                    } else {
                        EditorScreen(
                            file = targetFile,
                            repository = repository,
                            onBack = {
                                documents = repository.getAllDocuments()
                                activeFile = null
                            },
                            onSpeak = { text ->
                                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "omni_tts")
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
