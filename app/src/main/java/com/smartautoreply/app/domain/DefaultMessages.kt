package com.smartautoreply.app.domain

/** Default messages (Roman Urdu) plus ready-made English and Urdu templates for the editor. */
object DefaultMessages {

    data class Template(val label: String, val text: String)

    fun default(type: ModeType): String = romanUrdu(type)

    fun templates(type: ModeType): List<Template> = listOf(
        Template("Roman Urdu", romanUrdu(type)),
        Template("English", english(type)),
        Template("اردو", urdu(type)),
    )

    private fun romanUrdu(type: ModeType) = when (type) {
        ModeType.NAMAZ -> "Assalamualaikum! Main abhi Namaz parh raha hoon. Barah-e-karam intezar karein. Namaz ke baad aapko reply karunga. JazakAllah."
        ModeType.BUSY -> "Sorry! Main abhi kaam mein busy hoon. Free hokar aapko reply karunga."
        ModeType.SLEEP -> "Main abhi so raha hoon. Please message chhor dein. Main uthne ke baad reply karunga."
        ModeType.DRIVING -> "Main abhi driving kar raha hoon. Safety ki wajah se reply nahi kar sakta. Baad mein contact karunga."
        ModeType.DND -> "Main filhal available nahi hoon. Zaroorat parne par baad mein rabta karein."
        ModeType.CUSTOM -> "Main abhi safar mein hoon. Jald hi aapko reply karunga."
    }

    private fun english(type: ModeType) = when (type) {
        ModeType.NAMAZ -> "Assalamualaikum! I am offering Namaz right now. Please wait, I will reply after prayer. JazakAllah."
        ModeType.BUSY -> "Sorry! I'm busy with work right now. I'll reply as soon as I'm free."
        ModeType.SLEEP -> "I'm sleeping right now. Please leave a message and I'll reply when I wake up."
        ModeType.DRIVING -> "I'm driving right now and can't reply for safety reasons. I'll get back to you later."
        ModeType.DND -> "I'm not available at the moment. Please contact me later if needed."
        ModeType.CUSTOM -> "I'm travelling right now. I'll reply to you soon."
    }

    private fun urdu(type: ModeType) = when (type) {
        ModeType.NAMAZ -> "السلام علیکم! میں ابھی نماز پڑھ رہا ہوں۔ براہِ کرم انتظار کریں۔ نماز کے بعد آپ کو جواب دوں گا۔ جزاک اللہ۔"
        ModeType.BUSY -> "معذرت! میں ابھی کام میں مصروف ہوں۔ فارغ ہو کر آپ کو جواب دوں گا۔"
        ModeType.SLEEP -> "میں ابھی سو رہا ہوں۔ براہِ کرم پیغام چھوڑ دیں۔ اٹھنے کے بعد جواب دوں گا۔"
        ModeType.DRIVING -> "میں ابھی ڈرائیونگ کر رہا ہوں۔ حفاظت کی وجہ سے جواب نہیں دے سکتا۔ بعد میں رابطہ کروں گا۔"
        ModeType.DND -> "میں فی الحال دستیاب نہیں ہوں۔ ضرورت پڑنے پر بعد میں رابطہ کریں۔"
        ModeType.CUSTOM -> "میں ابھی سفر میں ہوں۔ جلد ہی آپ کو جواب دوں گا۔"
    }
}
