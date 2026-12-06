package com.ramu.voicealert

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

data class SupportedSource(
    val packageName: String,
    val displayName: String,
    val teluguSpeakName: String,
    val category: String
)

data class InstalledAppSource(
    val source: SupportedSource,
    val resolvedName: String,
    val appIcon: Drawable?
)

data class VoiceLanguageOption(
    val code: String,
    val nativeName: String,
    val englishName: String
)

object PaymentSources {
    val SUPPORTED_LANGUAGES = listOf(
        VoiceLanguageOption("te-IN", "తెలుగు", "Telugu"),
        VoiceLanguageOption("en-IN", "English (India)", "English"),
        VoiceLanguageOption("hi-IN", "हिन्दी", "Hindi"),
        VoiceLanguageOption("ta-IN", "தமிழ்", "Tamil"),
        VoiceLanguageOption("kn-IN", "ಕನ್ನಡ", "Kannada"),
        VoiceLanguageOption("ml-IN", "മലയാളം", "Malayalam"),
        VoiceLanguageOption("mr-IN", "मराठी", "Marathi"),
        VoiceLanguageOption("bn-IN", "বাংলা", "Bengali"),
        VoiceLanguageOption("gu-IN", "ગુજરાતી", "Gujarati"),
        VoiceLanguageOption("pa-IN", "ਪੰਜਾਬੀ", "Punjabi"),
        VoiceLanguageOption("or-IN", "ଓଡ଼ିଆ", "Odia"),
        VoiceLanguageOption("as-IN", "অসমীয়া", "Assamese"),
        VoiceLanguageOption("bilingual", "తెలుగు + English", "Bilingual Mix")
    )

    val ALL_SUPPORTED = listOf(
        SupportedSource("com.phonepe.app", "PhonePe", "ఫోన్ పే లో", "UPI App"),
        SupportedSource("com.phonepe.app.business", "PhonePe Business", "ఫోన్ పే బిజినెస్ లో", "Merchant App"),
        SupportedSource("com.google.android.apps.nbu.paisa.user", "Google Pay", "గూగుల్ పే లో", "UPI App"),
        SupportedSource("com.google.android.apps.nbu.paisa.merchant", "Google Pay for Business", "గూగుల్ పే బిజినెస్ లో", "Merchant App"),
        SupportedSource("net.one97.paytm", "Paytm", "పేటీఎం లో", "UPI App"),
        SupportedSource("com.paytm.business", "Paytm for Business", "పేటీఎం బిజినెస్ లో", "Merchant App"),
        SupportedSource("in.org.npci.upiapp", "BHIM UPI", "భీమ్ యూపీఐ లో", "UPI App"),
        SupportedSource("com.dreamplug.androidapp", "CRED", "క్రెడ్ లో", "UPI App"),
        SupportedSource("in.amazon.mShop.android.shopping", "Amazon Pay", "అమెజాన్ పే లో", "UPI App"),
        SupportedSource("com.naviapp", "Navi UPI", "నావి లో", "UPI App"),
        SupportedSource("money.super.payments", "Super.money", "సూపర్ మనీ లో", "UPI App"),
        SupportedSource("com.sbi.lotusintouch", "YONO SBI", "ఎస్బీఐ లో", "Bank App"),
        SupportedSource("com.snapwork.hdfc", "HDFC Bank", "హెచ్డీఎఫ్సీ లో", "Bank App"),
        SupportedSource("com.csam.icici.bank.imobile", "iMobile Pay (ICICI)", "ఐసీఐసీఐ లో", "Bank App"),
        SupportedSource("com.axis.mobile", "Axis Mobile", "యాక్సిస్ లో", "Bank App"),
        SupportedSource("com.msf.kbank.mobile", "Kotak Mobile Banking", "కోటక్ లో", "Bank App"),
        SupportedSource("com.bankofbaroda.mconnect", "bob World", "బ్యాంక్ ఆఫ్ బరోడా లో", "Bank App"),
        SupportedSource("com.google.android.apps.messaging", "Google Messages", "మీ ఖాతాలో", "Bank SMS"),
        SupportedSource("com.samsung.android.messaging", "Samsung Messages", "మీ ఖాతాలో", "Bank SMS"),
        SupportedSource("com.android.mms", "Default SMS", "మీ ఖాతాలో", "Bank SMS")
    )

    fun getInstalledSources(context: Context): List<InstalledAppSource> {
        val pm = context.packageManager
        return ALL_SUPPORTED.mapNotNull { source ->
            try {
                val appInfo = pm.getApplicationInfo(source.packageName, 0)
                val label = pm.getApplicationLabel(appInfo)?.toString()?.takeIf { it.isNotBlank() } ?: source.displayName
                val icon = pm.getApplicationIcon(appInfo)
                InstalledAppSource(source = source, resolvedName = label, appIcon = icon)
            } catch (e: PackageManager.NameNotFoundException) {
                null
            }
        }
    }

    fun findByPackage(packageName: String): SupportedSource? {
        return ALL_SUPPORTED.find { it.packageName == packageName }
    }

    fun buildSpeechPhrase(langCode: String, template: String, amountStr: String, appName: String, teluguSource: String): String {
        return when (langCode) {
            "te-IN" -> when (template) {
                "short" -> "మీ ఖాతాలో $amountStr రూపాయలు జమ అయ్యాయి"
                else -> "$teluguSource $amountStr రూపాయలు జమ అయ్యాయి"
            }
            "hi-IN" -> when (template) {
                "short" -> "आपके खाते में $amountStr रुपये प्राप्त हुए"
                else -> "$appName पर $amountStr रुपये प्राप्त हुए"
            }
            "ta-IN" -> when (template) {
                "short" -> "உங்கள் கணக்கில் $amountStr ரூபாய் வரவு வைக்கப்பட்டுள்ளது"
                else -> "$appName மூலம் $amountStr ரூபாய் பெறப்பட்டது"
            }
            "kn-IN" -> when (template) {
                "short" -> "ನಿಮ್ಮ ಖಾತೆಗೆ $amountStr ರೂಪಾಯಿ ಜಮೆಯಾಗಿದೆ"
                else -> "$appName ಮೂಲಕ $amountStr ರೂಪಾಯಿ ಸ್ವೀಕರಿಸಲಾಗಿದೆ"
            }
            "ml-IN" -> when (template) {
                "short" -> "നിങ്ങളുടെ അക്കൗണ്ടിൽ $amountStr രൂപ ലഭിച്ചു"
                else -> "$appName വഴി $amountStr രൂപ ലഭിച്ചു"
            }
            "mr-IN" -> when (template) {
                "short" -> "तुमच्या खात्यात $amountStr रुपये जमा झाले आहेत"
                else -> "$appName वर $amountStr रुपये प्राप्त झाले"
            }
            "bn-IN" -> when (template) {
                "short" -> "আপনার অ্যাকাউন্টে $amountStr টাকা জমা হয়েছে"
                else -> "$appName এ $amountStr টাকা গৃহীত হয়েছে"
            }
            "gu-IN" -> when (template) {
                "short" -> "તમારા ખાતામાં $amountStr રૂપિયા જમા થયા છે"
                else -> "$appName પર $amountStr રૂપિયા મળ્યા છે"
            }
            "pa-IN" -> when (template) {
                "short" -> "ਤੁਹਾਡੇ ਖਾਤੇ ਵਿੱਚ $amountStr ਰੁਪਏ ਜਮ੍ਹਾਂ ਹੋਏ ਹਨ"
                else -> "$appName ਰਾਹੀਂ $amountStr ਰੁਪਏ ਪ੍ਰਾਪਤ ਹੋਏ"
            }
            "or-IN" -> when (template) {
                "short" -> "ଆପଣଙ୍କ ଖାତାରେ $amountStr ଟଙ୍କା ଜମା ହୋଇଛି"
                else -> "$appName ରେ $amountStr ଟଙ୍କା ପ୍ରାପ୍ତ ହୋଇଛି"
            }
            "as-IN" -> when (template) {
                "short" -> "আপোনাৰ একাউণ্টত $amountStr টকা জমা হৈছে"
                else -> "$appName ত $amountStr টকা লাভ হৈছে"
            }
            "bilingual" -> "Received $amountStr rupees on $appName. $teluguSource $amountStr రూపాయలు జమ అయ్యాయి"
            else -> when (template) {
                "short" -> "Received $amountStr rupees"
                else -> "Received $amountStr rupees on $appName"
            }
        }
    }
}
