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
    KOREAN("ko", "한국어"),
    HINDI("hi", "हिन्दी"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    GERMAN("de", "Deutsch"),
    PORTUGUESE("pt", "Português"),
    ARABIC("ar", "العربية"),
    RUSSIAN("ru", "Русский"),
    INDONESIAN("id", "Bahasa Indonesia"),
    TURKISH("tr", "Türkçe"),
    ITALIAN("it", "Italiano"),
    VIETNAMESE("vi", "Tiếng Việt"),
    THAI("th", "ไทย"),
    BENGALI("bn", "বাংলা");

    fun toLocale(): Locale = when (this) {
        ENGLISH -> Locale.ENGLISH
        CHINESE -> Locale.SIMPLIFIED_CHINESE
        JAPANESE -> Locale.JAPANESE
        KOREAN -> Locale.KOREAN
        HINDI -> Locale.Builder().setLanguage("hi").setRegion("IN").build()
        SPANISH -> Locale.Builder().setLanguage("es").build()
        FRENCH -> Locale.FRENCH
        GERMAN -> Locale.GERMAN
        PORTUGUESE -> Locale.Builder().setLanguage("pt").build()
        ARABIC -> Locale.Builder().setLanguage("ar").build()
        RUSSIAN -> Locale.Builder().setLanguage("ru").build()
        INDONESIAN -> Locale.Builder().setLanguage("id").build()
        TURKISH -> Locale.Builder().setLanguage("tr").build()
        ITALIAN -> Locale.ITALIAN
        VIETNAMESE -> Locale.Builder().setLanguage("vi").build()
        THAI -> Locale.Builder().setLanguage("th").build()
        BENGALI -> Locale.Builder().setLanguage("bn").build()
    }
}

enum class AppLanguageOverride(val prefValue: String, val displayName: String) {
    AUTO("auto", "Auto"),
    ENGLISH("en", "English"),
    CHINESE("zh-CN", "中文"),
    JAPANESE("ja", "日本語"),
    KOREAN("ko", "한국어"),
    HINDI("hi", "हिन्दी"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    GERMAN("de", "Deutsch"),
    PORTUGUESE("pt", "Português"),
    ARABIC("ar", "العربية"),
    RUSSIAN("ru", "Русский"),
    INDONESIAN("id", "Bahasa Indonesia"),
    TURKISH("tr", "Türkçe"),
    ITALIAN("it", "Italiano"),
    VIETNAMESE("vi", "Tiếng Việt"),
    THAI("th", "ไทย"),
    BENGALI("bn", "বাংলা");

    fun toAppLanguageOrNull(): AppLanguage? = when (this) {
        AUTO -> null
        ENGLISH -> AppLanguage.ENGLISH
        CHINESE -> AppLanguage.CHINESE
        JAPANESE -> AppLanguage.JAPANESE
        KOREAN -> AppLanguage.KOREAN
        HINDI -> AppLanguage.HINDI
        SPANISH -> AppLanguage.SPANISH
        FRENCH -> AppLanguage.FRENCH
        GERMAN -> AppLanguage.GERMAN
        PORTUGUESE -> AppLanguage.PORTUGUESE
        ARABIC -> AppLanguage.ARABIC
        RUSSIAN -> AppLanguage.RUSSIAN
        INDONESIAN -> AppLanguage.INDONESIAN
        TURKISH -> AppLanguage.TURKISH
        ITALIAN -> AppLanguage.ITALIAN
        VIETNAMESE -> AppLanguage.VIETNAMESE
        THAI -> AppLanguage.THAI
        BENGALI -> AppLanguage.BENGALI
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
    val filterInternational: String,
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
    filterInternational = "International calls",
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
    privacyDialogBody = "ChaOS Dialer operates strictly on-device. Zero call recording and zero accessibility services. Optional internet calling uses microphone permission only during active calls.",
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
    intlAutoSubtitle = "SIM for local & roaming; online for international",
    internetCallingTitle = "International Calling"
)

private val ChineseStrings = EnglishStrings.copy(
    recents = "通话记录", contacts = "联系人", settings = "设置", filter = "筛选",
    filterAll = "全部", filterMissed = "未接", filterIncoming = "来电",
    filterOutgoing = "去电", filterAnswered = "已接来电", filterInternational = "国际通话", filterUnknown = "陌生号码来电",
    searchContacts = "搜索联系人", contactsHeader = "联系人", callHistoryHeader = "通话记录",
    syncGoogleContacts = "同步 Google 联系人", setup = "设置指南",
    addToContactsFmt = "将 %s 添加到联系人", clearCallHistory = "清除通话记录",
    remindCallBack = "提醒我回电", keepPermanently = "永久保留（关闭 24 小时隐身）",
    ghostCall24h = "隐身通话（24 小时后自动删除）", cancel = "取消", delete = "删除",
    close = "关闭", details = "详情", blockedCall = "已拦截来电", number = "号码", spam = "骚扰",
    callSettings = "通话设置", mobileNetworks = "移动网络", callForwarding = "呼叫转移设置",
    callWaiting = "呼叫等待", callWaitingSubtitle = "通话时通知我有其他来电",
    incomingCallSettings = "来电时状态设置", incomingCallSubtitle = "更多来电选项",
    callBlocklistSettings = "骚扰拦截设置", location = "归属地",
    locationSubtitle = "显示来电归属地，不自动添加国家代码", internationalCalls = "国际长途",
    intlAlwaysAsk = "始终询问", intlAlwaysAskSubtitle = "拨打国际号码时提供免费网络通话应用",
    intlAlwaysSim = "始终使用 SIM 卡", intlAlwaysSimSubtitle = "直接通过运营商网络拨打所有电话",
    autoAnswer = "自动接听", advancedSettings = "高级设置", checkForUpdates = "检查更新",
    checkingForUpdates = "正在检查更新…", latestVersionFmt = "已是最新版本 (v%s)",
    privacy = "隐私", aboutApp = "关于 ChaOS 拨号", privacyDialogTitle = "隐私与权限",
    privacyDialogBody = "ChaOS 拨号无通话录音、无无障碍服务。可选网络通话仅在通话期间使用麦克风权限。",
    gotIt = "知道了", on = "开启", off = "关闭", back = "返回",
    internationalCallTitle = "国际通话", freeOverInternet = "通过 Wi-Fi / 移动数据免费通话",
    callViaAppFmt = "通过 %s 通话", callViaSim = "通过 SIM 卡拨打",
    carrierRatesApply = "可能会产生运营商国际长途费用",
    noFreeAppsChina = "安装微信或其他网络通话应用即可免费拨打中国。",
    noFreeAppsGlobal = "未检测到免费网络通话应用，可安装微信、WhatsApp、Telegram 或 LINE。",
    updateAvailable = "发现新版本", whatsNew = "更新内容", updateNow = "立即更新",
    install = "安装", downloading = "正在下载…", downloadingPctFmt = "正在下载更新… %d%%",
    skip = "跳过", later = "稍后", internationalNumberFallback = "国际号码",
    regionChinaTag = "中国地区推荐", regionAsiaTag = "亚洲常用", regionKoreaTag = "韩国常用",
    regionChinaSub = "中国", languageLabel = "语言", languageAuto = "自动（系统 / 国家）",
    languageSubtitle = "跟随系统或国家语言，或手动选择",
    intlAutoLabel = "自动（离线 / 网络）", intlAutoSubtitle = "本地与漫游走 SIM；国际号码优先 WebRTC",
    internetCallingTitle = "国际通话"
)

private val JapaneseStrings = EnglishStrings.copy(
    recents = "履歴", contacts = "連絡先", settings = "設定", filter = "フィルター",
    filterAll = "すべて", filterMissed = "不在着信", filterIncoming = "着信",
    filterOutgoing = "発信", filterAnswered = "応答した通話", filterInternational = "国際通話", filterUnknown = "不明な番号からの通話",
    searchContacts = "連絡先を検索", contactsHeader = "連絡先", callHistoryHeader = "通話履歴",
    syncGoogleContacts = "Google 連絡先を同期", setup = "設定",
    addToContactsFmt = "%s を連絡先に追加", clearCallHistory = "通話履歴を削除",
    remindCallBack = "折り返しをリマインド", keepPermanently = "永久に保存（24時間自動削除をオフ）",
    ghostCall24h = "ゴースト通話（24時間後に自動削除）", cancel = "キャンセル", delete = "削除",
    close = "閉じる", details = "詳細", blockedCall = "着信拒否された通話", number = "番号", spam = "迷惑電話",
    callSettings = "通話設定", mobileNetworks = "モバイルネットワーク", callForwarding = "着信転送設定",
    callWaiting = "キャッチホン", callWaitingSubtitle = "通話中に別の着信を通知する",
    incomingCallSettings = "着信画面設定", incomingCallSubtitle = "その他の着信オプション",
    callBlocklistSettings = "着信拒否設定", location = "地域情報",
    locationSubtitle = "発信地域を表示、国番号を自動付与しない", internationalCalls = "国際電話",
    intlAlwaysAsk = "毎回確認", intlAlwaysAskSubtitle = "国際番号で無料通話アプリを提案する",
    intlAlwaysSim = "常に SIM を使用", intlAlwaysSimSubtitle = "すべての通話を携帯回線で直接発信",
    autoAnswer = "自動応答", advancedSettings = "詳細設定", checkForUpdates = "アップデートを確認",
    checkingForUpdates = "アップデートを確認中…", latestVersionFmt = "最新バージョンです (v%s)",
    privacy = "プライバシー", aboutApp = "ChaOS Dialer について", privacyDialogTitle = "プライバシーと権限",
    privacyDialogBody = "ChaOS Dialer は通話録音・ユーザー補助サービスを一切含みません。マイク権限はオプションのネット通話中のみ使用します。",
    gotIt = "了解", on = "オン", off = "オフ", back = "戻る",
    internationalCallTitle = "国際通話", freeOverInternet = "Wi-Fi / モバイル通信で無料通話",
    callViaAppFmt = "%s で通話", callViaSim = "SIM で発信",
    carrierRatesApply = "携帯会社の国際通話料金がかかる場合があります",
    noFreeAppsChina = "中国へ無料で通話するには WeChat などの通話アプリをインストールしてください。",
    noFreeAppsGlobal = "無料通話アプリが見つかりません。LINE、WhatsApp、Telegram、WeChat などをインストールできます。",
    updateAvailable = "アップデートがあります", whatsNew = "新機能", updateNow = "今すぐ更新",
    install = "インストール", downloading = "ダウンロード中…", downloadingPctFmt = "ダウンロード中… %d%%",
    skip = "スキップ", later = "後で", internationalNumberFallback = "国際番号",
    regionChinaTag = "中国でおすすめ", regionAsiaTag = "アジアで人気", regionKoreaTag = "韓国で人気",
    regionChinaSub = "中国", languageLabel = "言語", languageAuto = "自動（システム / 国）",
    languageSubtitle = "システムまたは国の言語に従うか手動選択",
    intlAutoLabel = "自動（オフライン / オンライン）", intlAutoSubtitle = "国内・ローミングは SIM、国際は WebRTC",
    internetCallingTitle = "国際通話"
)

private val KoreanStrings = EnglishStrings.copy(
    recents = "최근 기록", contacts = "연락처", settings = "설정", filter = "필터",
    filterAll = "전체", filterMissed = "부재중", filterIncoming = "수신",
    filterOutgoing = "발신 통화", filterAnswered = "응답한 통화", filterInternational = "국제 통화", filterUnknown = "알 수 없는 번호 통화",
    searchContacts = "연락처 검색", contactsHeader = "연락처", callHistoryHeader = "통화 기록",
    syncGoogleContacts = "Google 연락처 동기화", setup = "설정",
    addToContactsFmt = "%s 연락처에 추가", clearCallHistory = "통화 기록 삭제",
    remindCallBack = "다시 걸기 알림", keepPermanently = "영구 보관 (24시간 자동 삭제 끄기)",
    ghostCall24h = "고스트 통화 (24시간 후 자동 삭제)", cancel = "취소", delete = "삭제",
    close = "닫기", details = "상세정보", blockedCall = "차단된 통화", number = "번호", spam = "스팸",
    callSettings = "통화 설정", mobileNetworks = "모바일 네트워크", callForwarding = "착신 전환 설정",
    callWaiting = "통화 대기", callWaitingSubtitle = "통화 중 다른 수신 전화 알림",
    incomingCallSettings = "수신 전화 설정", incomingCallSubtitle = "추가 수신 전화 옵션",
    callBlocklistSettings = "차단 목록 설정", location = "지역 정보",
    locationSubtitle = "발신 지역 표시, 국가 코드 자동 입력 안 함", internationalCalls = "국제 전화",
    intlAlwaysAsk = "항상 묻기", intlAlwaysAskSubtitle = "국제 번호 발신 시 무료 통화 앱 제안",
    intlAlwaysSim = "항상 SIM 사용", intlAlwaysSimSubtitle = "모든 통화를 통신사 네트워크로 직접 연결",
    autoAnswer = "자동 응답", advancedSettings = "고급 설정", checkForUpdates = "업데이트 확인",
    checkingForUpdates = "업데이트 확인 중…", latestVersionFmt = "최신 버전입니다 (v%s)",
    privacy = "개인정보", aboutApp = "ChaOS Dialer 정보", privacyDialogTitle = "개인정보 및 권한",
    privacyDialogBody = "ChaOS Dialer는 통화 녹음과 접근성 서비스를 포함하지 않습니다. 마이크 권한은 선택적 인터넷 통화 중에만 사용합니다.",
    gotIt = "확인", on = "켜짐", off = "꺼짐", back = "뒤로",
    internationalCallTitle = "국제 통화", freeOverInternet = "Wi-Fi / 모바일 데이터로 무료 통화",
    callViaAppFmt = "%s(으)로 통화", callViaSim = "SIM으로 전화 걸기",
    carrierRatesApply = "통신사 국제 전화 요금이 부과될 수 있습니다",
    noFreeAppsChina = "중국으로 무료 통화하려면 WeChat 또는 다른 통화 앱을 설치하세요.",
    noFreeAppsGlobal = "무료 인터넷 통화 앱이 없습니다. KakaoTalk, WhatsApp, Telegram, WeChat, LINE 등을 설치할 수 있습니다.",
    updateAvailable = "업데이트 가능", whatsNew = "새로운 기능", updateNow = "지금 업데이트",
    install = "설치", downloading = "다운로드 중…", downloadingPctFmt = "업데이트 다운로드 중… %d%%",
    skip = "건너뛰기", later = "나중에", internationalNumberFallback = "국제 번호",
    regionChinaTag = "중국 추천", regionAsiaTag = "아시아 인기", regionKoreaTag = "한국 인기",
    regionChinaSub = "중국", languageLabel = "언어", languageAuto = "자동 (시스템 / 국가)",
    languageSubtitle = "시스템 또는 국가 언어를 따르거나 직접 선택",
    intlAutoLabel = "자동 (오프라인 / 온라인)", intlAutoSubtitle = "국내·로밍은 SIM, 국제 번호는 WebRTC",
    internetCallingTitle = "국제 통화"
)

private val HindiStrings = EnglishStrings.copy(
    recents = "हाल के", contacts = "संपर्क", settings = "सेटिंग्स", filter = "फ़िल्टर",
    filterAll = "सभी", filterMissed = "मिस्ड", filterIncoming = "इनकमिंग",
    filterOutgoing = "आउटगोइंग कॉल", filterAnswered = "उठाई गई कॉल", filterInternational = "अंतरराष्ट्रीय कॉल", filterUnknown = "अज्ञात नंबर से कॉल",
    searchContacts = "संपर्क खोजें", contactsHeader = "संपर्क", callHistoryHeader = "कॉल इतिहास",
    syncGoogleContacts = "Google संपर्क सिंक करें", setup = "सेटअप",
    addToContactsFmt = "%s को संपर्क में जोड़ें", clearCallHistory = "कॉल इतिहास मिटाएं",
    cancel = "रद्द करें", delete = "हटाएं", close = "बंद करें", details = "विवरण",
    blockedCall = "ब्लॉक की गई कॉल", number = "नंबर", spam = "स्पैम",
    callSettings = "कॉल सेटिंग्स", mobileNetworks = "मोबाइल नेटवर्क", callForwarding = "कॉल फ़ॉरवर्डिंग",
    callWaiting = "कॉल वेटिंग", callWaitingSubtitle = "कॉल के दौरान अन्य आने वाली कॉल की सूचना दें",
    incomingCallSettings = "इनकमिंग कॉल सेटिंग्स", incomingCallSubtitle = "अतिरिक्त इनकमिंग कॉल विकल्प",
    callBlocklistSettings = "ब्लॉकलिस्ट सेटिंग्स", location = "स्थान",
    internationalCalls = "अंतरराष्ट्रीय कॉल", intlAlwaysAsk = "हमेशा पूछें",
    intlAlwaysAskSubtitle = "अंतरराष्ट्रीय नंबरों के लिए मुफ़्त कॉलिंग ऐप दिखाएं",
    intlAlwaysSim = "हमेशा SIM उपयोग करें", intlAlwaysSimSubtitle = "सभी कॉल सीधे नेटवर्क से करें",
    autoAnswer = "ऑटो-उत्तर", advancedSettings = "एडवांस सेटिंग्स",
    checkForUpdates = "अपडेट जांचें", checkingForUpdates = "अपडेट जांचे जा रहे हैं…",
    latestVersionFmt = "आप नवीनतम संस्करण (v%s) पर हैं", privacy = "गोपनीयता",
    aboutApp = "ChaOS Dialer के बारे में", gotIt = "समझ गया", on = "चालू", off = "बंद", back = "वापस",
    internationalCallTitle = "अंतरराष्ट्रीय कॉल", freeOverInternet = "Wi-Fi / मोबाइल डेटा पर मुफ़्त",
    callViaAppFmt = "%s से कॉल करें", callViaSim = "SIM से कॉल करें",
    carrierRatesApply = "अंतरराष्ट्रीय कॉल शुल्क लागू हो सकता है",
    updateAvailable = "अपडेट उपलब्ध है", whatsNew = "क्या नया है", updateNow = "अभी अपडेट करें",
    install = "इंस्टॉल करें", downloading = "डाउनलोड हो रहा है…", downloadingPctFmt = "डाउनलोड हो रहा है… %d%%",
    skip = "छोड़ें", later = "बाद में", internationalNumberFallback = "अंतरराष्ट्रीय नंबर",
    languageLabel = "भाषा", languageAuto = "ऑटो (सिस्टम / देश)",
    languageSubtitle = "सिस्टम या देश की भाषा अपनाएं या खुद चुनें",
    intlAutoLabel = "ऑटो (ऑफ़लाइन / ऑनलाइन)", intlAutoSubtitle = "लोकल और रोमिंग में SIM; अंतरराष्ट्रीय के लिए WebRTC",
    internetCallingTitle = "अंतर्राष्ट्रीय कॉलिंग"
)

private val SpanishStrings = EnglishStrings.copy(
    recents = "Recientes", contacts = "Contactos", settings = "Ajustes", filter = "Filtro",
    filterAll = "Todas", filterMissed = "Perdidas", filterIncoming = "Entrantes",
    filterOutgoing = "Llamadas salientes", filterAnswered = "Llamadas respondidas", filterInternational = "Llamadas internacionales", filterUnknown = "Números desconocidos",
    searchContacts = "Buscar contactos", contactsHeader = "CONTACTOS", callHistoryHeader = "HISTORIAL",
    syncGoogleContacts = "Sincronizar Google", setup = "Configurar",
    addToContactsFmt = "Añadir %s a contactos", clearCallHistory = "Borrar historial",
    cancel = "Cancelar", delete = "Eliminar", close = "Cerrar", details = "Detalles",
    blockedCall = "Llamada bloqueada", number = "Número", spam = "SPAM",
    callSettings = "Ajustes de llamada", mobileNetworks = "Redes móviles", callForwarding = "Desvío de llamadas",
    callWaiting = "Llamada en espera", incomingCallSettings = "Llamadas entrantes",
    callBlocklistSettings = "Lista de bloqueo", location = "Ubicación",
    internationalCalls = "Llamadas internacionales", intlAlwaysAsk = "Preguntar siempre",
    intlAlwaysSim = "Usar siempre SIM", autoAnswer = "Respuesta automática",
    advancedSettings = "Ajustes avanzados", checkForUpdates = "Buscar actualizaciones",
    checkingForUpdates = "Buscando actualizaciones…", latestVersionFmt = "Estás en la última versión (v%s)",
    privacy = "Privacidad", aboutApp = "Acerca de ChaOS Dialer", gotIt = "Entendido",
    on = "Activado", off = "Desactivado", back = "Atrás",
    internationalCallTitle = "Llamada internacional", freeOverInternet = "Gratis por Wi-Fi / datos",
    callViaAppFmt = "Llamar por %s", callViaSim = "Llamar por SIM",
    carrierRatesApply = "Pueden aplicarse tarifas internacionales",
    updateAvailable = "Actualización disponible", whatsNew = "Novedades", updateNow = "Actualizar",
    install = "Instalar", downloading = "Descargando…", downloadingPctFmt = "Descargando… %d%%",
    skip = "Omitir", later = "Más tarde", internationalNumberFallback = "Número internacional",
    languageLabel = "Idioma", languageAuto = "Auto (sistema / país)",
    languageSubtitle = "Seguir idioma del sistema o país, o elegir manualmente",
    intlAutoLabel = "Auto (Sin conexión / En línea)", intlAutoSubtitle = "SIM local y roaming; WebRTC internacional",
    internetCallingTitle = "Llamadas internacionales"
)

private val FrenchStrings = EnglishStrings.copy(
    recents = "Récents", contacts = "Contacts", settings = "Paramètres", filter = "Filtrer",
    filterAll = "Tous", filterMissed = "Manqués", filterIncoming = "Entrants",
    filterOutgoing = "Appels sortants", filterAnswered = "Appels répondus", filterInternational = "Appels internationaux", filterUnknown = "Numéros inconnus",
    searchContacts = "Rechercher", contactsHeader = "CONTACTS", callHistoryHeader = "HISTORIQUE",
    syncGoogleContacts = "Synchroniser Google", setup = "Configuration",
    addToContactsFmt = "Ajouter %s aux contacts", clearCallHistory = "Effacer l'historique",
    cancel = "Annuler", delete = "Supprimer", close = "Fermer", details = "Détails",
    blockedCall = "Appel bloqué", number = "Numéro", spam = "SPAM",
    callSettings = "Paramètres d'appel", mobileNetworks = "Réseaux mobiles", callForwarding = "Transfert d'appel",
    callWaiting = "Appel en attente", incomingCallSettings = "Appels entrants",
    callBlocklistSettings = "Liste de blocage", location = "Localisation",
    internationalCalls = "Appels internationaux", intlAlwaysAsk = "Toujours demander",
    intlAlwaysSim = "Toujours utiliser SIM", autoAnswer = "Réponse automatique",
    advancedSettings = "Paramètres avancés", checkForUpdates = "Vérifier les mises à jour",
    checkingForUpdates = "Recherche de mises à jour…", latestVersionFmt = "Version à jour (v%s)",
    privacy = "Confidentialité", aboutApp = "À propos de ChaOS Dialer", gotIt = "Compris",
    on = "Activé", off = "Désactivé", back = "Retour",
    internationalCallTitle = "Appel international", freeOverInternet = "Gratuit via Wi-Fi / données",
    callViaAppFmt = "Appeler via %s", callViaSim = "Appeler via SIM",
    carrierRatesApply = "Des frais internationaux peuvent s'appliquer",
    updateAvailable = "Mise à jour disponible", whatsNew = "Nouveautés", updateNow = "Mettre à jour",
    install = "Installer", downloading = "Téléchargement…", downloadingPctFmt = "Téléchargement… %d%%",
    skip = "Ignorer", later = "Plus tard", internationalNumberFallback = "Numéro international",
    languageLabel = "Langue", languageAuto = "Auto (système / pays)",
    languageSubtitle = "Suivre le système ou choisir manuellement",
    intlAutoLabel = "Auto (Hors ligne / En ligne)", intlAutoSubtitle = "SIM local et itinérance ; WebRTC international",
    internetCallingTitle = "Appels internationaux"
)

private val GermanStrings = EnglishStrings.copy(
    recents = "Letzte", contacts = "Kontakte", settings = "Einstellungen", filter = "Filter",
    filterAll = "Alle", filterMissed = "Verpasst", filterIncoming = "Eingehend",
    filterOutgoing = "Ausgehend", filterAnswered = "Angenommen", filterInternational = "Auslandsanrufe", filterUnknown = "Unbekannte Nummern",
    searchContacts = "Kontakte suchen", contactsHeader = "KONTAKTE", callHistoryHeader = "ANRUFLISTE",
    syncGoogleContacts = "Google synchronisieren", setup = "Einrichten",
    addToContactsFmt = "%s speichern", clearCallHistory = "Anrufliste löschen",
    cancel = "Abbrechen", delete = "Löschen", close = "Schließen", details = "Details",
    blockedCall = "Blockierter Anruf", number = "Nummer", spam = "SPAM",
    callSettings = "Anrufeinstellungen", mobileNetworks = "Mobilfunknetze", callForwarding = "Rufumleitung",
    callWaiting = "Anklopfen", incomingCallSettings = "Eingehende Anrufe",
    callBlocklistSettings = "Sperrliste", location = "Standort",
    internationalCalls = "Auslandsanrufe", intlAlwaysAsk = "Immer fragen",
    intlAlwaysSim = "Immer SIM nutzen", autoAnswer = "Automatisch annehmen",
    advancedSettings = "Erweitert", checkForUpdates = "Nach Updates suchen",
    checkingForUpdates = "Suche nach Updates…", latestVersionFmt = "Aktuelle Version (v%s)",
    privacy = "Datenschutz", aboutApp = "Über ChaOS Dialer", gotIt = "OK",
    on = "Ein", off = "Aus", back = "Zurück",
    internationalCallTitle = "Auslandsanruf", freeOverInternet = "Kostenlos über WLAN / Daten",
    callViaAppFmt = "Über %s anrufen", callViaSim = "Über SIM anrufen",
    carrierRatesApply = "Auslandsgebühren können anfallen",
    updateAvailable = "Update verfügbar", whatsNew = "Neuigkeiten", updateNow = "Jetzt aktualisieren",
    install = "Installieren", downloading = "Wird geladen…", downloadingPctFmt = "Wird geladen… %d%%",
    skip = "Überspringen", later = "Später", internationalNumberFallback = "Auslandsnummer",
    languageLabel = "Sprache", languageAuto = "Auto (System / Land)",
    languageSubtitle = "System- oder Landessprache oder manuell",
    intlAutoLabel = "Auto (Offline / Online)", intlAutoSubtitle = "SIM lokal & Roaming; WebRTC international",
    internetCallingTitle = "Auslandsanrufe"
)

private val PortugueseStrings = EnglishStrings.copy(
    recents = "Recentes", contacts = "Contatos", settings = "Configurações", filter = "Filtro",
    filterAll = "Todas", filterMissed = "Perdidas", filterIncoming = "Recebidas",
    filterOutgoing = "Efetuadas", filterAnswered = "Atendidas", filterInternational = "Chamadas internacionais", filterUnknown = "Números desconhecidos",
    searchContacts = "Buscar contatos", contactsHeader = "CONTATOS", callHistoryHeader = "HISTÓRICO",
    syncGoogleContacts = "Sincronizar Google", setup = "Configurar",
    addToContactsFmt = "Adicionar %s", clearCallHistory = "Limpar histórico",
    cancel = "Cancelar", delete = "Excluir", close = "Fechar", details = "Detalhes",
    blockedCall = "Chamada bloqueada", number = "Número", spam = "SPAM",
    callSettings = "Configurações de chamada", mobileNetworks = "Redes móveis", callForwarding = "Encaminhamento",
    callWaiting = "Chamada em espera", incomingCallSettings = "Chamadas recebidas",
    callBlocklistSettings = "Lista de bloqueio", location = "Localização",
    internationalCalls = "Chamadas internacionais", intlAlwaysAsk = "Sempre perguntar",
    intlAlwaysSim = "Sempre usar SIM", autoAnswer = "Atendimento automático",
    advancedSettings = "Avançado", checkForUpdates = "Verificar atualizações",
    checkingForUpdates = "Verificando atualizações…", latestVersionFmt = "Você está na versão mais recente (v%s)",
    privacy = "Privacidade", aboutApp = "Sobre o ChaOS Dialer", gotIt = "Entendi",
    on = "Ligado", off = "Desligado", back = "Voltar",
    internationalCallTitle = "Chamada internacional", freeOverInternet = "Grátis via Wi-Fi / dados",
    callViaAppFmt = "Ligar via %s", callViaSim = "Ligar via SIM",
    carrierRatesApply = "Podem haver tarifas internacionais",
    updateAvailable = "Atualização disponível", whatsNew = "Novidades", updateNow = "Atualizar",
    install = "Instalar", downloading = "Baixando…", downloadingPctFmt = "Baixando… %d%%",
    skip = "Pular", later = "Depois", internationalNumberFallback = "Número internacional",
    languageLabel = "Idioma", languageAuto = "Auto (sistema / país)",
    languageSubtitle = "Seguir idioma do sistema ou escolher manualmente",
    intlAutoLabel = "Auto (Offline / Online)", intlAutoSubtitle = "SIM local e roaming; WebRTC internacional",
    internetCallingTitle = "Chamadas internacionais"
)

private val ArabicStrings = EnglishStrings.copy(
    recents = "الأخيرة", contacts = "جهات الاتصال", settings = "الإعدادات", filter = "تصفية",
    filterAll = "الكل", filterMissed = "فائتة", filterIncoming = "واردة",
    filterOutgoing = "صادرة", filterAnswered = "مُجابة", filterInternational = "مكالمات دولية", filterUnknown = "أرقام غير معروفة",
    searchContacts = "البحث في جهات الاتصال", contactsHeader = "جهات الاتصال", callHistoryHeader = "سجل المكالمات",
    syncGoogleContacts = "مزامنة Google", setup = "إعداد",
    addToContactsFmt = "إضافة %s", clearCallHistory = "مسح السجل",
    cancel = "إلغاء", delete = "حذف", close = "إغلاق", details = "التفاصيل",
    blockedCall = "مكالمة محظورة", number = "الرقم", spam = "مزعج",
    callSettings = "إعدادات المكالمات", mobileNetworks = "شبكات الجوال", callForwarding = "تحويل المكالمات",
    callWaiting = "انتظار المكالمات", incomingCallSettings = "المكالمات الواردة",
    callBlocklistSettings = "قائمة الحظر", location = "الموقع",
    internationalCalls = "المكالمات الدولية", intlAlwaysAsk = "اسأل دائماً",
    intlAlwaysSim = "استخدم SIM دائماً", autoAnswer = "رد تلقائي",
    advancedSettings = "إعدادات متقدمة", checkForUpdates = "التحقق من التحديثات",
    checkingForUpdates = "جاري التحقق…", latestVersionFmt = "لديك أحدث إصدار (v%s)",
    privacy = "الخصوصية", aboutApp = "حول ChaOS Dialer", gotIt = "حسناً",
    on = "مفعل", off = "متوقف", back = "رجوع",
    internationalCallTitle = "مكالمة دولية", freeOverInternet = "مجاناً عبر Wi-Fi / البيانات",
    callViaAppFmt = "اتصال عبر %s", callViaSim = "اتصال عبر SIM",
    carrierRatesApply = "قد تطبق رسوم المكالمات الدولية",
    updateAvailable = "تحديث متوفر", whatsNew = "الجديد", updateNow = "تحديث الآن",
    install = "تثبيت", downloading = "جاري التنزيل…", downloadingPctFmt = "جاري التنزيل… %d%%",
    skip = "تخطي", later = "لاحقاً", internationalNumberFallback = "رقم دولي",
    languageLabel = "اللغة", languageAuto = "تلقائي (النظام / البلد)",
    languageSubtitle = "اتبع لغة النظام أو اختر يدوياً",
    intlAutoLabel = "تلقائي (دون اتصال / إنترنت)", intlAutoSubtitle = "SIM محلي وتجوال؛ WebRTC دولي",
    internetCallingTitle = "المكالمات الدولية"
)

private val RussianStrings = EnglishStrings.copy(
    recents = "Недавние", contacts = "Контакты", settings = "Настройки", filter = "Фильтр",
    filterAll = "Все", filterMissed = "Пропущенные", filterIncoming = "Входящие",
    filterOutgoing = "Исходящие", filterAnswered = "Принятые", filterInternational = "Международные звонки", filterUnknown = "Неизвестные номера",
    searchContacts = "Поиск контактов", contactsHeader = "КОНТАКТЫ", callHistoryHeader = "ИСТОРИЯ ВЫЗОВОВ",
    syncGoogleContacts = "Синхронизация Google", setup = "Настройка",
    addToContactsFmt = "Добавить %s", clearCallHistory = "Очистить историю",
    cancel = "Отмена", delete = "Удалить", close = "Закрыть", details = "Подробнее",
    blockedCall = "Заблокирован", number = "Номер", spam = "СПАМ",
    callSettings = "Настройки вызовов", mobileNetworks = "Мобильные сети", callForwarding = "Переадресация",
    callWaiting = "Ожидание вызова", incomingCallSettings = "Входящие вызовы",
    callBlocklistSettings = "Чёрный список", location = "Местоположение",
    internationalCalls = "Международные звонки", intlAlwaysAsk = "Всегда спрашивать",
    intlAlwaysSim = "Всегда SIM", autoAnswer = "Автоответ",
    advancedSettings = "Расширенные", checkForUpdates = "Проверить обновления",
    checkingForUpdates = "Проверка обновлений…", latestVersionFmt = "Последняя версия (v%s)",
    privacy = "Конфиденциальность", aboutApp = "О ChaOS Dialer", gotIt = "Понятно",
    on = "Вкл", off = "Выкл", back = "Назад",
    internationalCallTitle = "Международный звонок", freeOverInternet = "Бесплатно через Wi-Fi / данные",
    callViaAppFmt = "Позвонить через %s", callViaSim = "Позвонить через SIM",
    carrierRatesApply = "Возможна оплата по тарифу оператора",
    updateAvailable = "Доступно обновление", whatsNew = "Что нового", updateNow = "Обновить",
    install = "Установить", downloading = "Загрузка…", downloadingPctFmt = "Загрузка… %d%%",
    skip = "Пропустить", later = "Позже", internationalNumberFallback = "Международный номер",
    languageLabel = "Язык", languageAuto = "Авто (система / страна)",
    languageSubtitle = "Язык системы или страны, либо вручную",
    intlAutoLabel = "Авто (офлайн / онлайн)", intlAutoSubtitle = "SIM локально и роуминг; WebRTC международно",
    internetCallingTitle = "Международные звонки"
)

private val IndonesianStrings = EnglishStrings.copy(
    recents = "Terbaru", contacts = "Kontak", settings = "Setelan", filter = "Filter",
    filterAll = "Semua", filterMissed = "Tak terjawab", filterIncoming = "Masuk",
    filterOutgoing = "Keluar", filterAnswered = "Dijawab", filterInternational = "Panggilan internasional",
    filterUnknown = "Nomor tak dikenal", searchContacts = "Cari kontak",
    contactsHeader = "KONTAK", callHistoryHeader = "RIWAYAT", callSettings = "Setelan panggilan",
    internationalCalls = "Panggilan internasional", languageLabel = "Bahasa",
    languageAuto = "Otomatis (sistem / negara)", internetCallingTitle = "Panggilan internasional"
)

private val TurkishStrings = EnglishStrings.copy(
    recents = "Son Aramalar", contacts = "Kişiler", settings = "Ayarlar", filter = "Filtre",
    filterAll = "Tümü", filterMissed = "Cevapsız", filterIncoming = "Gelen",
    filterOutgoing = "Giden", filterAnswered = "Cevaplanan", filterInternational = "Uluslararası aramalar",
    filterUnknown = "Bilinmeyen numaralar", searchContacts = "Kişi ara",
    contactsHeader = "KİŞİLER", callHistoryHeader = "ARAMA GEÇMİŞİ", callSettings = "Arama ayarları",
    internationalCalls = "Uluslararası aramalar", languageLabel = "Dil",
    languageAuto = "Otomatik (sistem / ülke)", internetCallingTitle = "Uluslararası aramalar"
)

private val ItalianStrings = EnglishStrings.copy(
    recents = "Recenti", contacts = "Contatti", settings = "Impostazioni", filter = "Filtro",
    filterAll = "Tutte", filterMissed = "Perse", filterIncoming = "In entrata",
    filterOutgoing = "In uscita", filterAnswered = "Risposte", filterInternational = "Chiamate internazionali",
    filterUnknown = "Numeri sconosciuti", searchContacts = "Cerca contatti",
    contactsHeader = "CONTATTI", callHistoryHeader = "CRONOLOGIA", callSettings = "Impostazioni chiamata",
    internationalCalls = "Chiamate internazionali", languageLabel = "Lingua",
    languageAuto = "Auto (sistema / paese)", internetCallingTitle = "Chiamate internazionali"
)

private val VietnameseStrings = EnglishStrings.copy(
    recents = "Gần đây", contacts = "Danh bạ", settings = "Cài đặt", filter = "Lọc",
    filterAll = "Tất cả", filterMissed = "Cuộc gọi nhỡ", filterIncoming = "Gọi đến",
    filterOutgoing = "Gọi đi", filterAnswered = "Đã nghe", filterInternational = "Cuộc gọi quốc tế",
    filterUnknown = "Số lạ", searchContacts = "Tìm danh bạ",
    contactsHeader = "DANH BẠ", callHistoryHeader = "LỊCH SỬ", callSettings = "Cài đặt cuộc gọi",
    internationalCalls = "Cuộc gọi quốc tế", languageLabel = "Ngôn ngữ",
    languageAuto = "Tự động (hệ thống / quốc gia)", internetCallingTitle = "Gọi quốc tế"
)

private val ThaiStrings = EnglishStrings.copy(
    recents = "ล่าสุด", contacts = "รายชื่อ", settings = "การตั้งค่า", filter = "ตัวกรอง",
    filterAll = "ทั้งหมด", filterMissed = "ไม่ได้รับ", filterIncoming = "สายเข้า",
    filterOutgoing = "โทรออก", filterAnswered = "รับสายแล้ว", filterInternational = "โทรต่างประเทศ",
    filterUnknown = "หมายเลขไม่รู้จัก", searchContacts = "ค้นหารายชื่อ",
    contactsHeader = "รายชื่อ", callHistoryHeader = "ประวัติการโทร", callSettings = "การตั้งค่าการโทร",
    internationalCalls = "โทรต่างประเทศ", languageLabel = "ภาษา",
    languageAuto = "อัตโนมัติ (ระบบ / ประเทศ)", internetCallingTitle = "โทรต่างประเทศ"
)

private val BengaliStrings = EnglishStrings.copy(
    recents = "সাম্প্রতিক", contacts = "পরিচিতি", settings = "সেটিংস", filter = "ফিল্টার",
    filterAll = "সব", filterMissed = "মিসড", filterIncoming = "ইনকামিং",
    filterOutgoing = "আউটগোয়িং", filterAnswered = "উত্তর দেওয়া", filterInternational = "আন্তর্জাতিক কল",
    filterUnknown = "অজানা নম্বর", searchContacts = "পরিচিতি খুঁজুন",
    contactsHeader = "পরিচিতি", callHistoryHeader = "কল ইতিহাস", callSettings = "কল সেটিংস",
    internationalCalls = "আন্তর্জাতিক কল", languageLabel = "ভাষা",
    languageAuto = "অটো (সিস্টেম / দেশ)", internetCallingTitle = "আন্তর্জাতিক কলিং"
)

val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }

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
        val baseLang = sysLang.substringBefore('-').substringBefore('_')
        when (baseLang) {
            "zh" -> return AppLanguage.CHINESE
            "ja" -> return AppLanguage.JAPANESE
            "ko" -> return AppLanguage.KOREAN
            "hi" -> return AppLanguage.HINDI
            "es" -> return AppLanguage.SPANISH
            "fr" -> return AppLanguage.FRENCH
            "de" -> return AppLanguage.GERMAN
            "pt" -> return AppLanguage.PORTUGUESE
            "ar" -> return AppLanguage.ARABIC
            "ru" -> return AppLanguage.RUSSIAN
            "id", "in" -> return AppLanguage.INDONESIAN
            "tr" -> return AppLanguage.TURKISH
            "it" -> return AppLanguage.ITALIAN
            "vi" -> return AppLanguage.VIETNAMESE
            "th" -> return AppLanguage.THAI
            "bn" -> return AppLanguage.BENGALI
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
        AppLanguage.HINDI -> HindiStrings
        AppLanguage.SPANISH -> SpanishStrings
        AppLanguage.FRENCH -> FrenchStrings
        AppLanguage.GERMAN -> GermanStrings
        AppLanguage.PORTUGUESE -> PortugueseStrings
        AppLanguage.ARABIC -> ArabicStrings
        AppLanguage.RUSSIAN -> RussianStrings
        AppLanguage.INDONESIAN -> IndonesianStrings
        AppLanguage.TURKISH -> TurkishStrings
        AppLanguage.ITALIAN -> ItalianStrings
        AppLanguage.VIETNAMESE -> VietnameseStrings
        AppLanguage.THAI -> ThaiStrings
        AppLanguage.BENGALI -> BengaliStrings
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
