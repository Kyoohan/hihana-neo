package com.skh.hihanaevo

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * 17.0 투어 첫 장의 소개 영상 — 앱에 든 파일(res/raw/tour_17.mp4, 1.3MB)을 소리 없이 되풀이해 틉니다. 짧고 작아서 오프닝 영상과 달리
 * 받지 않고 앱에 넣었습니다(인터넷 없이도 나옴). 만든 곳: 작업 폴더 film17(HyperFrames). iOS TourFilm.swift 와 같은 동작입니다.
 * 지금 보고 있는 장([active])이고 앱이 앞에 있을 때만 재생합니다. '애니메이션 끄기'거나 재생하지 못하면 17 로고 정지 화면.
 */
@Composable
internal fun TourFilm(active: Boolean, description: String, modifier: Modifier = Modifier) {
    val animate = remember { ValueAnimator.areAnimatorsEnabled() }
    var failed by remember { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(1080f / 1200f)
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF1B1147))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (!animate || failed) {
            VersionLogo(17, 168.dp)
        } else {
            val play = active && resumed
            AndroidView(
                factory = { FilmView(it, R.raw.tour_17) { failed = true } },
                update = { it.setPlaying(play) },
                onRelease = { it.release() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** 화면에 붙어 있는 동안만 재생기를 쥡니다 — 장을 멀리 넘기면 풀고, 돌아오면 처음부터 다시 엽니다. */
private class FilmView(context: Context, private val res: Int, private val onFail: () -> Unit) : TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var ready = false
    private var playing = false

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    fun setPlaying(on: Boolean) {
        playing = on
        val p = player ?: return
        if (ready) runCatching { if (on) p.start() else if (p.isPlaying) p.pause() }
    }

    fun release() {
        ready = false
        player?.let { runCatching { it.release() } }
        player = null
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        release()
        val p = MediaPlayer()
        player = p
        try {
            p.setSurface(Surface(st))
            p.setDataSource(context, Uri.parse("android.resource://${context.packageName}/$res"))
            p.setVolume(0f, 0f)
            p.isLooping = true
            p.setOnPreparedListener { if (player === p) { ready = true; if (playing) it.start() else it.seekTo(0) } }
            p.setOnErrorListener { _, _, _ -> onFail(); true }
            p.prepareAsync()
        } catch (_: Exception) {
            release()
            onFail()
        }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { release(); return true }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
}
