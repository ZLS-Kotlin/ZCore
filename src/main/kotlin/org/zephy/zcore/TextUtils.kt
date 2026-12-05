package org.zephy.zcore

import net.minecraft.network.chat.Component
import java.util.Collections
import java.util.regex.Pattern

object TextUtils {
    private val ADD_COLOR_REGEX = Regex("(?<!\\\\)&(?![^0-9a-fk-or]|$)")
    private val REMOVE_FORMATTING_REGEX = Regex("[§&][0-9a-fk-or]")
    private val JS_REGEX = Regex("^/(.*)/([a-z]*)$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    private val regexCache: MutableMap<String, Pattern> = Collections.synchronizedMap(LRUCacheMap(512))

    @JvmStatic
    fun addColor(text: String?): String = text.toString().replace(ADD_COLOR_REGEX, "§")

    @JvmStatic
    fun removeFormatting(text: String): String = text.replace(REMOVE_FORMATTING_REGEX, "")

    @JvmStatic
    fun toComponent(text: String): TextComponent = TextComponent(text)

    @JvmStatic
    fun toComponent(value: Any?): TextComponent = when (value) {
        is Component -> toTextComponent(value)
        null -> TextComponent()
        else -> TextComponent(value.toString())
    }

    @JvmStatic
    fun toTextComponent(component: Component): TextComponent = component as? TextComponent ?: TextComponent(component)

    @JvmStatic
    fun getFormattedText(component: Component): String = toTextComponent(component).formattedText

    @JvmStatic
    fun getUnformattedText(component: Component): String = toTextComponent(component).unformattedText

    @JvmStatic
    fun getText(component: Component, formatted: Boolean): String =
        if (formatted) getFormattedText(component) else getUnformattedText(component).lowercase()

    @JvmStatic
    fun toFormattedString(value: Any?): String = when (value) {
        null -> ""
        is Component -> getFormattedText(value)
        else -> value.toString()
    }

    @JvmStatic
    fun toComponentList(content: Any?): List<TextComponent> = when (content) {
        null -> emptyList()
        is Component -> listOf(toTextComponent(content))
        is Array<*> -> content.map { toComponent(it) }
        is Iterable<*> -> content.map { toComponent(it) }
        else -> content.toString().split("\n").map { toComponent(it) }
    }

    @JvmStatic
    fun joinFormatted(content: Any?, separator: String): String = when (content) {
        null -> ""
        is Component -> getFormattedText(content)
        is Array<*> -> content.joinToString(separator) { toFormattedString(it) }
        is Iterable<*> -> content.joinToString(separator) { toFormattedString(it) }
        else -> content.toString()
    }

    @JvmStatic
    fun parseRegexString(input: String): Pattern = regexCache.getOrPut(input) {
        val match = JS_REGEX.matchEntire(input)
            ?: throw IllegalArgumentException("Invalid regex format. Use /pattern/flags")
        val (pattern, flags) = match.destructured
        var javaFlags = 0
        for (flag in flags.lowercase()) {
            javaFlags = javaFlags or when (flag) {
                'i' -> Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
                'm' -> Pattern.MULTILINE
                's' -> Pattern.DOTALL
                'u' -> Pattern.UNICODE_CASE
                else -> 0
            }
        }
        Pattern.compile(pattern, javaFlags)
    }

    @JvmStatic
    @JvmOverloads
    fun literalPattern(text: String, ignoreCase: Boolean = true): Pattern = regexCache.getOrPut("\u0000literal:$ignoreCase:$text") {
        Pattern.compile(Pattern.quote(text), if (ignoreCase) Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE else 0)
    }
}
