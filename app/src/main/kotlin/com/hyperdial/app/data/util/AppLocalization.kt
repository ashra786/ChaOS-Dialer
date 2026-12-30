package com.hyperdial.app.data.util

import android.content.Context
import android.content.res.Configuration
import android.telephony.TelephonyManager
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class AppLanguage(val languageTag: String, val displayName: String) {
    ENGLISH("en", "English"),
    CHINESE("zh-CN", "中文"),
    JAPANESE("ja", "日本語"),
    KOREAN("ko", "한국어");

    fun toLocale(): Locale = when (this) {
        ENGLISH -> Locale.ENGLISH
        CHINESE -> Locale.SIMPLIFIED_CHINESE
        JAPANESE -> Locale.JAPANESE
        KOREAN -> Locale.KOREAN
    }
}

enum class AppLanguageOverride(val prefValue: String, val displayName: String) {
    AUTO("auto", "Auto"),
    ENGLISH("en", "English"),
    CHINESE("zh-CN", "中文"),
    JAPANESE("ja", "日本語"),
    KOREAN("ko", "한국어");

    fun toAppLanguageOrNull(): AppLanguage? = when (this) {
        AUTO -> null
        ENGLISH -> AppLanguage.ENGLISH
        CHINESE -> AppLanguage.CHINESE
        JAPANESE -> AppLanguage.JAPANESE
        KOREAN -> AppLanguage.KOREAN
    }

    companion object {
        fun fromPref(raw: String?): AppLanguageOverride =
            entries.firstOrNull { it.prefValue.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

data class AppStrings(
    val recents: String,
    val contacts: String,
    val settings: String,
    val filter: String,
    val filterAll: String,
    val filterMissed: String,
    val filterIncoming: String,
    val filterOutgoing: String,
    val filterAnswered: String,
    val filterUnknown: String,
    val searchContacts: String,
    val contactsHeader: String,
    val callHistoryHeader: String,
    val syncGoogleContacts: String,
    val setup: String,
    val addToContactsFmt: String,
    val clearCallHistory: String,
    val remindCallBack: String,
    val keepPermanently: String,
    val ghostCall24h: String,
    val cancel: String,
    val delete: String,
    val close: String,
    val details: String,
    val blockedCall: String,
    val number: String,
    val spam: String,
    val callSettings: String,
    val mobileNetworks: String,
    val callForwarding: String,
    val callWaiting: String,
    val callWaitingSubtitle: String,
    val incomingCallSettings: String,
    val incomingCallSubtitle: String,
    val callBlocklistSettings: String,
    val location: String,
    val locationSubtitle: String,
    val internationalCalls: String,
    val intlAlwaysAsk: String,
    val intlAlwaysAskSubtitle: String,
    val intlAlwaysSim: String,
    val intlAlwaysSimSubtitle: String,
    val autoAnswer: String,
    val advancedSettings: String,
    val checkForUpdates: String,
    val checkingForUpdates: String,
    val latestVersionFmt: String,
    val privacy: String,
    val aboutApp: String,
    val privacyDialogTitle: String,
    val privacyDialogBody: String,
    val gotIt: String,
    val on: String,
    val off: String,
    val back: String,
    val internationalCallTitle: String,
    val freeOverInternet: String,
    val callViaAppFmt: String,
    val callViaSim: String,
    val carrierRatesApply: String,
    val noFreeAppsChina: String,
    val noFreeAppsGlobal: String,
    val updateAvailable: String,
    val whatsNew: String,
    val updateNow: String,
    val install: String,
    val downloading: String,
    val downloadingPctFmt: String,
    val skip: String,
    val later: String,
    val internationalNumberFallback: String,
    val regionChinaTag: String,
    val regionAsiaTag: String,
    val regionKoreaTag: String,
    val regionChinaSub: String,
    val languageLabel: String,
    val languageAuto: String,
    val languageSubtitle: String,
    val intlAutoLabel: String,
    val intlAutoSubtitle: String,
    val internetCallingTitle: String
)

private val EnglishStrings = AppStrings(
    recents = "Recents",
    contacts = "Contacts",
    settings = "Settings",
    filter = "Filter",
    filterAll = "All",
    filterMissed = "Missed",
    filterIncoming = "Incoming",
    filterOutgoing = "Outgoing calls",
    filterAnswered = "Answered calls",
    filterUnknown = "Calls from unknown numbers",
    searchContacts = "Search contacts",
    contactsHeader = "CONTACTS",
    callHistoryHeader = "CALL HISTORY",
    syncGoogleContacts = "Sync Google contacts",
    setup = "Setup",
    addToContactsFmt = "Add %s to contacts",
    clearCallHistory = "Clear call history",
    remindCallBack = "Remind me to call back",
    keepPermanently = "Keep permanently (disable Ghost 24h)",
    ghostCall24h = "Ghost call (auto-delete in 24h)",
    cancel = "Cancel",
    delete = "Delete",
    close = "Close",
    details = "Details",
    blockedCall = "Blocked call",
    number = "Number",
    spam = "SPAM",
    callSettings = "Call settings",
    mobileNetworks = "Mobile networks",
    callForwarding = "Call-forwarding settings",
    callWaiting = "Call waiting",
    callWaitingSubtitle = "During a call, notify me of other incoming calls",
    incomingCallSettings = "Incoming call settings",
    incomingCallSubtitle = "Additional incoming call options",
    callBlocklistSettings = "Call blocklist settings",
    location = "Location",
    locationSubtitle = "Show contact location, Don't auto-dial country code",
    internationalCalls = "International calls",
    intlAlwaysAsk = "Always ask",
    intlAlwaysAskSubtitle = "Offer free calling apps for international numbers",
    intlAlwaysSim = "Always use SIM",
    intlAlwaysSimSubtitle = "Place all calls directly through carrier network",
    autoAnswer = "Auto-answer",
    advancedSettings = "Advanced settings",
    checkForUpdates = "Check for updates",
    checkingForUpdates = "Checking for updates…",
    latestVersionFmt = "You're on the latest version (v%s)",
    privacy = "Privacy",
    aboutApp = "About ChaOS Dialer",
    privacyDialogTitle = "Privacy & Permissions",
    privacyDialogBody = "ChaOS Dialer operates strictly on-device. It contains zero call recording features, zero microphone capture APIs, and zero accessibility services. Contacts, call logs, and motion gestures are processed directly on your device.",
    gotIt = "Got it",
    on = "On",
    off = "Off",
    back = "Back",
    internationalCallTitle = "International call",
    freeOverInternet = "Free over Wi-Fi / mobile data",
    callViaAppFmt = "Call via %s",
    callViaSim = "Call via SIM",
    carrierRatesApply = "Carrier international rates may apply",
    noFreeAppsChina = "Install WeChat or another calling app for free calls to China over internet.",
    noFreeAppsGlobal = "No free internet calling apps detected. You can install WhatsApp, Telegram, WeChat, or LINE.",
    updateAvailable = "Update available",
    whatsNew = "What's new",
    updateNow = "Update now",
    install = "Install",
    downloading = "Downloading…",
    downloadingPctFmt = "Downloading update… %d%%",
    skip = "Skip",
    later = "Later",
    internationalNumberFallback = "International number",
    regionChinaTag = "Recommended in China",
    regionAsiaTag = "Popular in Asia",
    regionKoreaTag = "Popular in Korea",
    regionChinaSub = "China",
    languageLabel = "Language",
    languageAuto = "Auto (system / country)",
    languageSubtitle = "Follow system or country language, or pick manually",
    intlAutoLabel = "Auto (Offline / Online)",
    intlAutoSubtitle = "SIM for local & roaming; WebRTC for international",
    internetCallingTitle = "Internet calling (WebRTC)"
)

private val ChineseStrings = AppStrings(
    recents = "通话记录",
    contacts = "联系人",
    settings = "设置",
    filter = "筛选",
    filterAll = "全部",
    filterMissed = "未接",
    filterIncoming = "来电",
    filterOutgoing = "去电",
    filterAnswered = "已接来电",
    filterUnknown = "陌生号码来电",
    searchContacts = "搜索联系人",
    contactsHeader = "联系人",
    callHistoryHeader = "通话记录",
    syncGoogleContacts = "同步 Google 联系人",
    setup = "设置指南",
    addToContactsFmt = "将 %s 添加到联系人",
    clearCallHistory = "清除通话记录",
    remindCallBack = "提醒我回电",
    keepPermanently = "永久保留（关闭 24 小时隐身）",
    ghostCall24h = "隐身通话（24 小时后自动删除）",
    cancel = "取消",
    delete = "删除",
    close = "关闭",
    details = "详情",
    blockedCall = "已拦截来电",
    number = "号码",
    spam = "骚扰",
    callSettings = "通话设置",
    mobileNetworks = "移动网络",
    callForwarding = "呼叫转移设置",
    callWaiting = "呼叫等待",
    callWaitingSubtitle = "通话时通知我有其他来电",
    incomingCallSettings = "来电时状态设置",
    incomingCallSubtitle = "更多来电选项",
    callBlocklistSettings = "骚扰拦截设置",
    location = "归属地",
    locationSubtitle = "显示来电归属地，不自动添加国家代码",
    internationalCalls = "国际长途",
    intlAlwaysAsk = "始终询问",
    intlAlwaysAskSubtitle = "拨打国际号码时提供免费网络通话应用",
    intlAlwaysSim = "始终使用 SIM 卡",
    intlAlwaysSimSubtitle = "直接通过运营商网络拨打所有电话",
    autoAnswer = "自动接听",
    advancedSettings = "高级设置",
    checkForUpdates = "检查更新",
    checkingForUpdates = "正在检查更新…",
    latestVersionFmt = "已是最新版本 (v%s)",
    privacy = "隐私",
    aboutApp = "关于 ChaOS 拨号",
    privacyDialogTitle = "隐私与权限",
    privacyDialogBody = "ChaOS 拨号完全在本地运行。不包含通话录音、麦克风采集或无障碍服务。联系人、通话记录和手势均在您的设备上直接处理。",
    gotIt = "知道了",
    on = "开启",
    off = "关闭",
    back = "返回",
    internationalCallTitle = "国际通话",
    freeOverInternet = "通过 Wi-Fi / 移动数据免费通话",
    callViaAppFmt = "通过 %s 通话",
    callViaSim = "通过 SIM 卡拨打",
    carrierRatesApply = "可能会产生运营商国际长途费用",
    noFreeAppsChina = "安装微信或其他网络通话应用即可免费拨打中国。",
    noFreeAppsGlobal = "未检测到免费网络通话应用，可安装微信、WhatsApp、Telegram 或 LINE。",
    updateAvailable = "发现新版本",
    whatsNew = "更新内容",
    updateNow = "立即更新",
    install = "安装",
    downloading = "正在下载…",
    downloadingPctFmt = "正在下载更新… %d%%",
    skip = "跳过",
    later = "稍后",
    internationalNumberFallback = "国际号码",
    regionChinaTag = "中国地区推荐",
    regionAsiaTag = "亚洲常用",
    regionKoreaTag = "韩国常用",
    regionChinaSub = "中国",
    languageLabel = "语言",
    languageAuto = "自动（系统 / 国家）",
    languageSubtitle = "跟随系统或国家语言，或手动选择",
    intlAutoLabel = "自动（离线 / 网络）",
    intlAutoSubtitle = "本地与漫游走 SIM；国际号码优先 WebRTC",
    internetCallingTitle = "网络通话 (WebRTC)"
)

private val JapaneseStrings = AppStrings(
    recents = "履歴",
    contacts = "連絡先",
    settings = "設定",
    filter = "フィルター",
    filterAll = "すべて",
    filterMissed = "不在着信",
    filterIncoming = "着信",
    filterOutgoing = "発信",
    filterAnswered = "応答した通話",
    filterUnknown = "不明な番号からの通話",
    searchContacts = "連絡先を検索",
    contactsHeader = "連絡先",
    callHistoryHeader = "通話履歴",
    syncGoogleContacts = "Google 連絡先を同期",
    setup = "設定",
    addToContactsFmt = "%s を連絡先に追加",
    clearCallHistory = "通話履歴を削除",
    remindCallBack = "折り返しをリマインド",
    keepPermanently = "永久に保存（24時間自動削除をオフ）",
    ghostCall24h = "ゴースト通話（24時間後に自動削除）",
    cancel = "キャンセル",
    delete = "削除",
    close = "閉じる",
    details = "詳細",
    blockedCall = "着信拒否された通話",
    number = "番号",
    spam = "迷惑電話",
    callSettings = "通話設定",
    mobileNetworks = "モバイルネットワーク",
    callForwarding = "着信転送設定",
    callWaiting = "キャッチホン",
    callWaitingSubtitle = "通話中に別の着信を通知する",
    incomingCallSettings = "着信画面設定",
    incomingCallSubtitle = "その他の着信オプション",
    callBlocklistSettings = "着信拒否設定",
    location = "地域情報",
    locationSubtitle = "発信地域を表示、国番号を自動付与しない",
    internationalCalls = "国際電話",
    intlAlwaysAsk = "毎回確認",
    intlAlwaysAskSubtitle = "国際番号で無料通話アプリを提案する",
    intlAlwaysSim = "常に SIM を使用",
    intlAlwaysSimSubtitle = "すべての通話を携帯回線で直接発信",
    autoAnswer = "自動応答",
    advancedSettings = "詳細設定",
    checkForUpdates = "アップデートを確認",
    checkingForUpdates = "アップデートを確認中…",
    latestVersionFmt = "最新バージョンです (v%s)",
    privacy = "プライバシー",
    aboutApp = "ChaOS Dialer について",
    privacyDialogTitle = "プライバシーと権限",
    privacyDialogBody = "ChaOS Dialer は端末内で完結して動作します。通話録音、マイク録音 API、ユーザー補助サービスは一切含みません。連絡先・通話履歴・ジェスチャーは端末内で処理されます。",
    gotIt = "了解",
    on = "オン",
    off = "オフ",
    back = "戻る",
    internationalCallTitle = "国際通話",
    freeOverInternet = "Wi-Fi / モバイル通信で無料通話",
    callViaAppFmt = "%s で通話",
    callViaSim = "SIM で発信",
    carrierRatesApply = "携帯会社の国際通話料金がかかる場合があります",
    noFreeAppsChina = "中国へ無料で通話するには WeChat などの通話アプリをインストールしてください。",
    noFreeAppsGlobal = "無料通話アプリが見つかりません。LINE、WhatsApp、Telegram、WeChat などをインストールできます。",
    updateAvailable = "アップデートがあります",
    whatsNew = "新機能",
    updateNow = "今すぐ更新",
    install = "インストール",
    downloading = "ダウンロード中…",
    downloadingPctFmt = "ダウンロード中… %d%%",
    skip = "スキップ",
    later = "後で",
    internationalNumberFallback = "国際番号",
    regionChinaTag = "中国でおすすめ",
    regionAsiaTag = "アジアで人気",
    regionKoreaTag = "韓国で人気",
    regionChinaSub = "中国",
    languageLabel = "言語",
    languageAuto = "自動（システム / 国）",
    languageSubtitle = "システムまたは国の言語に従うか手動選択",
    intlAutoLabel = "自動（オフライン / オンライン）",
    intlAutoSubtitle = "国内・ローミングは SIM、国際は WebRTC",
    internetCallingTitle = "インターネット通話 (WebRTC)"
)

private val KoreanStrings = AppStrings(
    recents = "최근 기록",
    contacts = "연락처",
    settings = "설정",
    filter = "필터",
    filterAll = "전체",
    filterMissed = "부재중",
    filterIncoming = "수신",
    filterOutgoing = "발신 통화",
    filterAnswered = "응답한 통화",
    filterUnknown = "알 수 없는 번호 통화",
    searchContacts = "연락처 검색",
    contactsHeader = "연락처",
    callHistoryHeader = "통화 기록",
    syncGoogleContacts = "Google 연락처 동기화",
    setup = "설정",
    addToContactsFmt = "%s 연락처에 추가",
    clearCallHistory = "통화 기록 삭제",
    remindCallBack = "다시 걸기 알림",
    keepPermanently = "영구 보관 (24시간 자동 삭제 끄기)",
    ghostCall24h = "고스트 통화 (24시간 후 자동 삭제)",
    cancel = "취소",
    delete = "삭제",
    close = "닫기",
    details = "상세정보",
    blockedCall = "차단된 통화",
    number = "번호",
    spam = "스팸",
    callSettings = "통화 설정",
    mobileNetworks = "모바일 네트워크",
    callForwarding = "착신 전환 설정",
    callWaiting = "통화 대기",
    callWaitingSubtitle = "통화 중 다른 수신 전화 알림",
    incomingCallSettings = "수신 전화 설정",
    incomingCallSubtitle = "추가 수신 전화 옵션",
    callBlocklistSettings = "차단 목록 설정",
    location = "지역 정보",
    locationSubtitle = "발신 지역 표시, 국가 코드 자동 입력 안 함",
    internationalCalls = "국제 전화",
    intlAlwaysAsk = "항상 묻기",
    intlAlwaysAskSubtitle = "국제 번호 발신 시 무료 통화 앱 제안",
    intlAlwaysSim = "항상 SIM 사용",
    intlAlwaysSimSubtitle = "모든 통화를 통신사 네트워크로 직접 연결",
    autoAnswer = "자동 응답",
    advancedSettings = "고급 설정",
    checkForUpdates = "업데이트 확인",
    checkingForUpdates = "업데이트 확인 중…",
    latestVersionFmt = "최신 버전입니다 (v%s)",
    privacy = "개인정보",
    aboutApp = "ChaOS Dialer 정보",
    privacyDialogTitle = "개인정보 및 권한",
    privacyDialogBody = "ChaOS Dialer는 기기 내에서만 동작합니다. 통화 녹음, 마이크 캡처 API, 접근성 서비스를 포함하지 않습니다. 연락처, 통화 기록, 제스처는 기기에서 직접 처리됩니다.",
    gotIt = "확인",
    on = "켜짐",
    off = "꺼짐",
    back = "뒤로",
    internationalCallTitle = "국제 통화",
    freeOverInternet = "Wi-Fi / 모바일 데이터로 무료 통화",
    callViaAppFmt = "%s(으)로 통화",
    callViaSim = "SIM으로 전화 걸기",
    carrierRatesApply = "통신사 국제 전화 요금이 부과될 수 있습니다",
    noFreeAppsChina = "중국으로 무료 통화하려면 WeChat 또는 다른 통화 앱을 설치하세요.",
    noFreeAppsGlobal = "무료 인터넷 통화 앱이 없습니다. KakaoTalk, WhatsApp, Telegram, WeChat, LINE 등을 설치할 수 있습니다.",
    updateAvailable = "업데이트 가능",
    whatsNew = "새로운 기능",
    updateNow = "지금 업데이트",
    install = "설치",
    downloading = "다운로드 중…",
    downloadingPctFmt = "업데이트 다운로드 중… %d%%",
    skip = "건너뛰기",
    later = "나중에",
    internationalNumberFallback = "국제 번호",
    regionChinaTag = "중국 추천",
    regionAsiaTag = "아시아 인기",
    regionKoreaTag = "한국 인기",
    regionChinaSub = "중국",
    languageLabel = "언어",
    languageAuto = "자동 (시스템 / 국가)",
    languageSubtitle = "시스템 또는 국가 언어를 따르거나 직접 선택",
    intlAutoLabel = "자동 (오프라인 / 온라인)",
    intlAutoSubtitle = "국내·로밍은 SIM, 국제 번호는 WebRTC",
    internetCallingTitle = "인터넷 통화 (WebRTC)"
)

val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }

/**
 * Pure-Kotlin auto-detector mapping system language OR country (SIM / network / locale)
 * to the app UI language:
 * - China (zh / CN) -> Simplified Chinese
 * - Japan (ja / JP) -> Japanese
 * - Korea (ko / KR) -> Korean
 * - India & all other countries -> English
 */
object AppLocalization {

    private val _currentLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    fun detectLanguage(
        systemLanguage: String?,
        simCountryIso: String?,
        networkCountryIso: String?,
        localeCountryIso: String?,
        override: AppLanguageOverride = AppLanguageOverride.AUTO
    ): AppLanguage {
        override.toAppLanguageOrNull()?.let { return it }

        val sysLang = systemLanguage?.trim()?.lowercase(Locale.ROOT).orEmpty()
        when {
            sysLang == "zh" || sysLang.startsWith("zh-") || sysLang.startsWith("zh_") ->
                return AppLanguage.CHINESE
            sysLang == "ja" || sysLang.startsWith("ja-") || sysLang.startsWith("ja_") ->
                return AppLanguage.JAPANESE
            sysLang == "ko" || sysLang.startsWith("ko-") || sysLang.startsWith("ko_") ->
                return AppLanguage.KOREAN
        }

        val country = listOf(networkCountryIso, simCountryIso, localeCountryIso)
            .map { it?.trim()?.uppercase(Locale.ROOT).orEmpty() }
            .firstOrNull { it.length == 2 }
            .orEmpty()

        return when (country) {
            "CN" -> AppLanguage.CHINESE
            "JP" -> AppLanguage.JAPANESE
            "KR" -> AppLanguage.KOREAN
            else -> AppLanguage.ENGLISH
        }
    }

    fun stringsFor(language: AppLanguage): AppStrings = when (language) {
        AppLanguage.CHINESE -> ChineseStrings
        AppLanguage.JAPANESE -> JapaneseStrings
        AppLanguage.KOREAN -> KoreanStrings
        AppLanguage.ENGLISH -> EnglishStrings
    }

    fun configure(context: Context): AppLanguage {
        val telephony = runCatching { context.getSystemService(TelephonyManager::class.java) }.getOrNull()
        val sysLocale = runCatching {
            context.resources.configuration.locales.get(0)
        }.getOrNull() ?: Locale.getDefault()
        val override = DialerPreferences.getLanguageOverride(context)

        val detected = detectLanguage(
            systemLanguage = sysLocale.language,
            simCountryIso = telephony?.simCountryIso,
            networkCountryIso = telephony?.networkCountryIso,
            localeCountryIso = sysLocale.country,
            override = override
        )
        _currentLanguage.value = detected
        return detected
    }

    fun wrapContextWithDetectedLocale(base: Context): Context {
        val detected = configure(base)
        val locale = detected.toLocale()
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
        }
        return runCatching { base.createConfigurationContext(config) }.getOrDefault(base)
    }
}
