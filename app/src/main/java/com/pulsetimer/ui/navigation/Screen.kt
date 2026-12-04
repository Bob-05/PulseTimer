package com.pulsetimer.ui.navigation

sealed class Screen(val route: String) {
    data object LegalConsent : Screen("legal_consent")
    data object Onboarding : Screen("onboarding")
    data object Main : Screen("main")
    data object Execution : Screen("execution")
    data object Settings : Screen("settings")

    /**
     * История тренировок — отдельный экран: сюда ведут строка в настройках
     * и кнопка на экране завершения. Детали открываются листом.
     */
    data object History : Screen("history")

    /**
     * Полноэкранный просмотрщик юридического документа.
     * Маршрут: `legal_document/{type}`, где type = "privacy" | "terms".
     */
    data object LegalDocument : Screen("legal_document") {
        const val ARG_TYPE = "type"
        const val TYPE_PRIVACY = "privacy"
        const val TYPE_TERMS = "terms"
        fun routeFor(type: String): String = "$route/$type"
    }
}