package com.thoramp.audio

import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class ThorPlaybackService : MediaSessionService() {
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = null
}
