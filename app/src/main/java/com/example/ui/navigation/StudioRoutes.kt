package com.example.ui.navigation

object StudioRoutes {
    const val HOME = "home"
    const val IMPORT = "import"
    const val ANALYSIS = "analysis/{projectId}"
    const val RANKED_CLIPS = "clips/{projectId}"
    const val PREVIEW = "preview/{clipId}"
    const val EDITOR = "editor/{clipId}"
    const val EXPORT = "export/{projectId}?clipId={clipId}"
    const val HISTORY = "history"
    const val SETTINGS = "settings"

    fun analysis(projectId: Long) = "analysis/$projectId"
    fun rankedClips(projectId: Long) = "clips/$projectId"
    fun preview(clipId: Long) = "preview/$clipId"
    fun editor(clipId: Long) = "editor/$clipId"
    fun export(projectId: Long, clipId: Long = -1L) = "export/$projectId?clipId=$clipId"
}
