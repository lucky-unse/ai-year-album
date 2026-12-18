package kr.aialbum.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kr.aialbum.app.ui.AlbumApp
import kr.aialbum.app.ui.theme.AiAlbumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AiAlbumTheme {
                AlbumApp()
            }
        }
    }
}
