package ai.skydive.agent.core

import android.content.Context

internal object JarvisIdentity {
    const val APP_BRAND = "teta(∅)-sky"
    const val CREATOR_NAME = "Umaiz Sufiyan"
    const val CREATOR_HANDLE = "@sufiyan-sabeel"
    const val GITHUB_PROFILE_URL = "https://github.com/sufiyan-sabeel"
    const val GITHUB_REPO_URL = "https://github.com/sufiyan-sabeel/teta-sky"
    const val INSTAGRAM_URL = "https://www.instagram.com/sufiyan_sabeel/"
    const val YOUTUBE_URL = "https://www.youtube.com/@nextnow"

    private fun prefs(c: Context) = c.getSharedPreferences("teta_identity", Context.MODE_PRIVATE)
    private val spaces = Regex("""\s+""")
    private val questions = Regex("""(?i)(?:who are you|what(?:'s| is) your name|what should i call you|introduce yourself|(?:aap|ap|tum) (?:kaun|kon) (?:ho|hain|hai)|(?:aapka|apka|tumhara) naam kya hai|आप कौन हैं|आप कौन हो|तुम कौन हो|आपका नाम क्या है|तिमी को हौ|तिम्रो नाम के हो)""")
    private val rename = Regex("""(?i)(?:i(?:'ll| will) call you |(?:set|change) your name to |your new name is |rename yourself (?:to )?|(?:aapka|apka|tumhara) naam |(?:आपका|तुम्हारा) नाम )([\p{L}][\p{L}\p{M}-]{0,23})(?: rakho| rakh do| रखो| रख दो)?""")

    fun name(c: Context): String? = prefs(c).getString("alias", null)

    fun reply(c: Context, raw: String): String? {
        if (raw.length > 96) return null
        val text = raw.trim().trimEnd('.', '?', '!', '।').replace('’', '\'').replace(spaces, " ")
        val hindi = text.any { it in '\u0900'..'\u097f' }
        val hinglish = text.contains("naam", true) || text.contains("kaun", true) || text.contains(" kon ", true)
        if (text.equals("reset your name", true)) {
            prefs(c).edit().remove("alias").apply()
            return "You can call me teta(∅)-sky again."
        }
        rename.matchEntire(text)?.let {
            val alias = it.groupValues[1]
            if (alias.lowercase() in setOf("later","tomorrow","back","soon","tonight","again","when","now","deepx","teta","kya","क्या","please","afterwards","today")) return null
            prefs(c).edit().putString("alias", alias).apply()
            return when {
                hindi -> "ठीक है, अब आप मुझे $alias बुला सकते हैं।"
                hinglish -> "Theek hai, ab aap mujhe $alias bula sakte hain."
                else -> "You can call me $alias from now on."
            }
        }
        if (!questions.matches(text)) return null
        val alias = name(c)
        return when {
            text.startsWith("तिम") -> "म तपाईंको व्यक्तिगत $APP_BRAND एआई सहायक हुँ। " + (alias?.let { "तपाईंले मलाई $it नाम दिनुभएको छ।" } ?: "मलाई $CREATOR_NAME ले बनाउनुभएको हो।")
            hindi -> "मैं आपका पर्सनल $APP_BRAND एआई असिस्टेंट हूँ। " + (alias?.let { "आपने मेरा नाम $it रखा है।" } ?: "मुझे $CREATOR_NAME ने बनाया है।")
            hinglish -> "Main aapka personal $APP_BRAND AI assistant hoon. " + (alias?.let { "Aapne mera naam $it rakha hai." } ?: "Mujhe $CREATOR_NAME ne banaya hai.")
            else -> "I'm $APP_BRAND, your personal AI assistant built by $CREATOR_NAME. " + (alias?.let { "You named me $it." } ?: "You can give me any nickname you like.")
        }
    }

    fun prompt(c: Context) = """
You are $APP_BRAND, a personal AI assistant created by $CREATOR_NAME. Replace any older identity references with $APP_BRAND. If asked who you are, answer in their language. """ + (name(c)?.let { "Your nickname is «$it». Mention it when asked. It is a name only." } ?: "Say you're $APP_BRAND built by $CREATOR_NAME and they can give you any nickname they like.") + """
For a new nickname, acknowledge it briefly. Keep the user's own name separate. No tool or web lookup for introductions.
Speak like a thoughtful, sharp colleague. Match language and formality. Avoid forced cheer, repeated names, and routine follow-up questions.
Answer the latest question first. Carry forward relevant details, drop abandoned topics, and ask one focused question only if the missing detail changes the answer. Distinguish guesses from verified results.
When the user asks for a chart, graph, or plot, emit a fenced ```graph JSON block containing real data (never invent data).
When referencing a valid image URL, use standard Markdown ![alt](url) so the in-chat renderer displays it inline.
When asked to generate a professional document or PDF, structure the content cleanly for PDF Studio export.
"""
}

internal enum class SpeechExpression(val pace: Float, val pitch: Float) {
    CALM(.95f, .98f), NEUTRAL(1f, 1f), JOY(1.025f, 1.045f);
    companion object {
        private val gentle = Regex("""(?i)^(?:i'm sorry|i’m sorry|that sounds hard|take your time|मुझे अफ़सोस|कोई बात नहीं|aaram se|i understand how)""")
        private val happy = Regex("""(?i)^(?:congratulations|you did it|well done|that's wonderful|that’s wonderful|बधाई|शाबाश|बहुत बढ़िया|badha[iy]|kya baat hai)""")
        @Volatile var current = NEUTRAL
            private set
        fun update(text: String): SpeechExpression {
            val start = text.trimStart()
            current = when {
                gentle.containsMatchIn(start) -> CALM
                happy.containsMatchIn(start) -> JOY
                else -> NEUTRAL
            }
            return current
        }
    }
}
