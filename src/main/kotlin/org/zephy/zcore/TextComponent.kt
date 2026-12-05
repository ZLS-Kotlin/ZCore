package org.zephy.zcore

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.item.ItemStack
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.HoverEvent
import net.minecraft.util.FormattedCharSequence
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.TextColor
import net.minecraft.network.chat.ComponentContents
import net.minecraft.util.StringDecomposer
import net.minecraft.ChatFormatting
import net.minecraft.core.registries.BuiltInRegistries
import java.net.URI
import java.util.Optional
import java.util.concurrent.ThreadLocalRandom
import kotlin.streams.toList
import net.minecraft.network.chat.FontDescription
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.Entity

//#if MC>=26.1
import net.minecraft.world.item.ItemStackTemplate
//#endif

/**
 * A wrapper around the Minecraft Text class and it's various inheritors.
 *
 * This class acts as a container for "pairs". A pair is a string of text
 * that is associated with a particular [Style]. Unlike Minecraft's Text
 * class, this container is a list, not a tree, which makes them much easier
 * to work with. It iterates over its parts as script objects, so it can be iterated
 * over.
 *
 * Importantly, instances of [TextComponent] are immutable. Methods for
 * "mutation" exist, but they return new instances of [TextComponent]. See
 * [withText] for an example.
 *
 * @see Text
 */
// Note: For the sake of the Text implementations, parts[0] is the "self" part,
//       and parts[1..] are the siblings, but the exposed CT API treats this as
//       a container of individual parts
class TextComponent private constructor(
    private val parts: MutableList<Part>,
    private val chatLineId: Int = -1,
    private val isRecursive: Boolean = false,
) : Component, Iterable<Any> {
    /**
     * Creates an empty [TextComponent] with a single, unstyled, empty part.
     */
    constructor() : this(listOf(Part("", Style.EMPTY)))

    /**
     * Creates a [TextComponent] from a variable number of objects. These
     * objects can be:
     * - A plain string possibly containing formatting codes. If the string has
     *   formatting codes, it will be split into different parts accordingly
     * - A [TextComponent], whose parts will be appended in sequence to this
     *   [TextComponent]'s list of parts
     * - A [Text] object, which acts as a single part
     * - A JS object, which must contain a "text" key, and can optionally contain
     *   any of the [Style] keys:
     *   - color: a [TextColor] or string format of a [TextColor], [Formatting], or a hex value
     *   - bold: boolean
     *   - italic: boolean
     *   - underline: boolean
     *   - strikethrough: boolean
     *   - obfuscated: boolean
     *   - clickEvent: object with { action: [ClickEvent.Action] or string format of a [ClickEvent.Action], value: string or null }
     *   - hoverEvent: object with { action: [HoverEvent.Action], string format of a [HoverEvent.Action], or null, value: string or null }
     *   - insertion: string or null
     *   - font: string format of an [net.minecraft.util.Identifier]
     *
     * @see Style
     */
    constructor(vararg parts: Any) : this(parts.flatMap(Part::of).toMutableList().let {
        if (it.isEmpty()) mutableListOf(Part("", Style.EMPTY)) else it
    })

    /**
     * Returns the text of all parts concatenated without formatting codes.
     */
    val unformattedText by lazy {
        parts.fold("") { prev, curr -> prev + curr.text }
    }

    /**
     * Returns the text of all parts concatenated with formatting codes.
     */
    val formattedText by lazy {
        parts.fold("") { prev, curr -> prev + curr.style_.formatCodes() + curr.text }
    }

    /**
     * Get the chat line ID of this message, if it exists. The chat line can be used
     * to easily edit or delete a message later via [ChatLib.editChat] and
     * [ChatLib.deleteChat].
     *
     * @return the chat line ID of the message, or -1 if this [TextComponent] does
     *         not have an associated chat line ID.
     */
    fun getChatLineId() = chatLineId

    /**
     * @return a new [TextComponent] with the given chat line id
     */
    @JvmOverloads
    fun withChatLineId(id: Int = ThreadLocalRandom.current().nextInt()) = copy(chatLineId = id)

    /**
     * If this [TextComponent] is recursive, sending this instance (via [chat] or
     * [actionBar]) may trigger other `chat` triggers as if it had been received by
     * the server. [TextComponent]s are non-recursive by default.
     *
     * @return true if the message can trigger other triggers.
     */
    fun isRecursive(): Boolean = isRecursive

    /**
     * Sets whether the message can trigger other triggers.
     *
     * @param recursive true if message can trigger other triggers.
     */
    @JvmOverloads
    fun withRecursive(recursive: Boolean = true) = copy(isRecursive = recursive)

    /**
     * @return a new [TextComponent] with the specified [value] appended to the end.
     *         This accepts all types of objects that the vararg constructor does.
     */
    fun withText(value: Any) = copy(parts = (parts + Part.of(value)).toMutableList())

    /**
     * @return a new [TextComponent] with the specified [value] inserted at [index].
     *         This accepts all types of objects that the vararg constructor does.
     */
    fun withTextAt(index: Int, value: Any) = copy(parts = (parts.take(index) + Part.of(value) + parts.drop(index)).toMutableList())

    /**
     * @return a new [TextComponent] without the part at [index]
     */
    fun withoutTextAt(index: Int) = copy(parts = (parts.take(index) + parts.drop(index + 1)).toMutableList())

    /**
     * Edits this text component, replacing it with the given [newText]. Note that
     * this compares [TextComponent]s based on [formattedText]; if an exact match
     * is needed, use [ChatLib.editChat] in conjunction with a chat line ID.
     */
    fun edit(newText: TextComponent) = apply {
        requireNotNull(chatBridge) { "Editing chat messages needs a chat bridge (provided by ZJS)" }.edit(this, newText)
    }

    /**
     * Edits this text component, replacing it with a new [TextComponent] from the
     * given [parts]. Note that this compares [TextComponent]s based on
     * [formattedText]; if an exact match is needed, use [ChatLib.editChat] in
     * conjunction with a chat line ID.
     */
    fun edit(vararg parts: Any) = edit(TextComponent(*parts))

    /**
     * Deletes this text component. Note that this compares [TextComponent]s based on
     * [formattedText]; if an exact match is needed, use [ChatLib.editChat] in conjunction
     * with a chat line ID.
     */
    fun delete() = apply {
        requireNotNull(chatBridge) { "Deleting chat messages needs a chat bridge (provided by ZJS)" }.delete(this)
    }

    /**
     * Sends this [TextComponent] to the players chat.
     *
     * Note that this is purely client-side, and will not be sent to the server. If [isRecursive],
     * will trigger any matching `chat` triggers
     *
     * @see ChatLib.chat
     * @see ChatLib.say
     */
    fun chat() = apply {
        if (ZCore.getMinecraft().player == null) return@apply

        if (chatLineId != -1) {
            requireNotNull(chatBridge) { "Chat line ids need a chat bridge (provided by ZJS)" }.sendWithId(this)
            return@apply
        }

        if (isRecursive) {
            ZCore.scheduleTask {
                ZCore.getMinecraft().connection?.handleSystemChat(ClientboundSystemChatPacket(this, false))
            }
            return@apply
        }
        ZCore.synchronizedTask {
            //#if MC<=12111
            //$$ZCore.getMinecraft().gui.chat.addMessage(this.toMutableText())
            //#elseif MC<26.2
            //$$ZCore.getMinecraft().gui.chat.addClientSystemMessage(this.toMutableText())
            //#else
            ZCore.getMinecraft().gui.hud.chat.addClientSystemMessage(this.toMutableText())
            //#endif
        }
    }

    /**
     * Sends this [TextComponent] to the players action bar.
     *
     * If [isRecursive], will trigger any matching `actionBar` triggers
     *
     * @see ChatLib.actionBar
     */
    fun actionBar() = apply {
        if (ZCore.getMinecraft().player == null) return@apply

        if (isRecursive) {
            ZCore.scheduleTask {
                ZCore.getMinecraft().connection?.handleSystemChat(ClientboundSystemChatPacket(this, true))
            }
            return@apply
        }
        ZCore.synchronizedTask {
            //#if MC<=12111
            //$$ZCore.getMinecraft().player?.displayClientMessage(this.toMutableText(), true)
            //#else
            ZCore.getMinecraft().player?.sendSystemMessage(this.toMutableText())
            //#endif
        }
    }

    override fun toString() = formattedText

    fun toMutableText() = Component.empty().apply {
        parts.forEach(::append)
    }

    // Make this method manually to avoid exposing it as a public API
    private fun copy(
        parts: MutableList<Part> = this.parts,
        chatLineId: Int = this.chatLineId,
        isRecursive: Boolean = this.isRecursive,
    ) = TextComponent(parts, chatLineId, isRecursive)

    //////////
    // Text //
    //////////

    override fun getContents(): ComponentContents = parts[0].content

    override fun getString(): String = parts[0].text

    override fun getStyle(): Style = parts[0].style_

    override fun getSiblings(): MutableList<Component> = parts.drop(1).toMutableList()

    override fun getVisualOrderText(): FormattedCharSequence = FormattedCharSequence { visitor ->
        var i = 0
        parts.all {
            it.text.codePoints().toList().all { cp ->
                visitor.accept(i++, it.style, cp)
            }
        }
    }

    // "List<part object>" impl
    // This interface doesn't actually implement List, as that would cause Rhino to convert it to a JS
    // array when returned from a Java API
    val size by parts::size

    operator fun contains(element: Any?) = parts.any { scriptBridge.areEqual(element, it.partObject) }

    fun containsAll(elements: Collection<Any?>) = elements.all(::contains)

    operator fun get(index: Int) = parts[index].partObject

    fun indexOf(element: Any?) = parts.indexOfFirst { it.partObject == element }

    fun isEmpty() = parts.isEmpty()

    override fun iterator() = parts.map(Part::partObject).iterator()

    private class Part(val content: PartContent) : Component {
        val text by content::text
        val style_ by content::style_

        val partObject: Any by lazy {
            val values = linkedMapOf<String, Any?>("text" to text)
            if (style_.color != null) values["color"] = style_.color
            if (style_.isBold) values["bold"] = true
            if (style_.isItalic) values["italic"] = true
            if (style_.isUnderlined) values["underline"] = true
            if (style_.isStrikethrough) values["strikethrough"] = true
            if (style_.isObfuscated) values["obfuscated"] = true
            style_.clickEvent?.let { event ->
                values["clickEvent"] = linkedMapOf<String, Any?>(
                    "action" to event.action().serializedName,
                    "value" to getEventValue(event),
                )
            }
            style_.hoverEvent?.let { event ->
                values["hoverEvent"] = linkedMapOf<String, Any?>(
                    "action" to event.action().serializedName,
                    "value" to getEventValue(event),
                )
            }
            if (style_.insertion != null) values["insertion"] = style_.insertion
            if (style_.font.toString() != "minecraft:default") values["font"] = style_.font
            scriptBridge.newObject(values)
        }

        constructor(text: String, style: Style) : this(PartContent(text, style))

        override fun getContents(): ComponentContents = content

        override fun getString(): String = text

        override fun getStyle(): Style = style_

        override fun getSiblings(): MutableList<Component> = mutableListOf()

        override fun getString(length: Int): String = text.take(length)

        override fun getVisualOrderText(): FormattedCharSequence = FormattedCharSequence { visitor ->
            text.codePoints().toList().withIndex().all { (index, cp) ->
                visitor.accept(index, style_, cp)
            }
        }

        companion object {
            fun of(obj: Any?): List<Part> = when (obj) {
                is Part -> listOf(obj)
                is TextComponent -> obj.parts
                is Component -> {
                    val parts = mutableListOf<Part>()

                    //#if MC>=26.4
                    //$$obj.contents.visitUnbounded({ style, text ->
                    //#else
                    obj.contents.visit({ style, text ->
                    //#endif
                        parts.add(Part(text, style))
                        Optional.empty<Any>()
                    }, obj.style)

                    parts + obj.siblings.flatMap(::of)
                }
                is CharSequence -> {
                    val parts = mutableListOf<Part>()
                    val builder = StringBuilder()
                    var lastStyle = Style.EMPTY

                    StringDecomposer.iterateFormatted(TextUtils.addColor(obj.toString()), 0, Style.EMPTY) { _, style, cp ->
                        if (style != lastStyle) {
                            parts.add(Part(builder.toString(), lastStyle))
                            lastStyle = style
                            builder.clear()
                        }
                        builder.appendCodePoint(cp)
                        true
                    }

                    if (builder.isNotEmpty()) {
                        parts.add(Part(builder.toString(), lastStyle))

                    }

                    parts
                }
                is Map<*, *> -> {
                    val text = obj["text"] ?: throw IllegalArgumentException("Expected TextComponent part to have a \"text\" key")
                    require(text is CharSequence) { "TextComponent part's \"text\" key must be a string" }
                    listOf(Part(TextUtils.addColor(text.toString()), jsObjectToStyle(obj)))
                }
                is List<*> -> obj.flatMap(::of)
                null -> emptyList()
                else -> throw IllegalArgumentException("Cannot convert ${obj::class.simpleName} to TextComponent part")
            }
        }
    }

    // Must be a separate class since Text and TextContent have an identical "visit" method which fails loom remapping
    private class PartContent(val text: String, val style_: Style) : ComponentContents {
        //#if MC>=26.4
        //$$override fun <T : Any> visitUnbounded(visitor: FormattedText.ContentConsumer<T>): Optional<T> = visitor.accept(text)
        //#else
        override fun <T : Any> visit(visitor: FormattedText.ContentConsumer<T>): Optional<T> = visitor.accept(text)
        //#endif

        override fun codec(): MapCodec<out ComponentContents> = CODEC

        //#if MC>=26.4
        //$$override fun <T : Any> visitUnbounded(visitor: FormattedText.StyledContentConsumer<T>, style: Style): Optional<T> {
        //#else
        override fun <T : Any> visit(visitor: FormattedText.StyledContentConsumer<T>, style: Style): Optional<T> {
        //#endif
            return visitor.accept(this.style_.applyTo(style), text)
        }

        companion object {
            private val CODEC: MapCodec<PartContent> = RecordCodecBuilder.mapCodec { builder ->
                builder.group(
                    Codec.STRING.fieldOf("text").forGetter(PartContent::text),
                    Style.Serializer.CODEC.fieldOf("style").forGetter(PartContent::style_),
                ).apply(builder) { text, style -> PartContent(text, style) }
            }
        }
    }

    interface ScriptBridge {
        fun newObject(values: Map<String, Any?>): Any
        fun areEqual(a: Any?, b: Any?): Boolean
    }

    interface ChatBridge {
        fun sendWithId(message: TextComponent)
        fun edit(message: TextComponent, newText: TextComponent)
        fun delete(message: TextComponent)
    }

    companion object {
        @JvmStatic
        var scriptBridge: ScriptBridge = object : ScriptBridge {
            override fun newObject(values: Map<String, Any?>): Any = values
            override fun areEqual(a: Any?, b: Any?): Boolean = a == b
        }

        @JvmStatic
        var chatBridge: ChatBridge? = null

        private fun toIdentifier(id: String): Identifier =
            Identifier.withDefaultNamespace(if (':' in id) id else "minecraft:$id")

        private fun unwrapEntity(obj: Any): Entity? = listOf("toMC", "getMcValue").firstNotNullOfOrNull { name ->
            runCatching { obj.javaClass.getMethod(name).invoke(obj) as? Entity }.getOrNull()
        }

        private val colorToFormatChar = ChatFormatting.entries.mapNotNull { format ->
            TextColor.fromLegacyFormat(format)?.let { it to format }
        }.toMap()

        internal fun jsObjectToStyle(obj: Map<*, *>): Style {
            return Style.EMPTY
                .withColor(obj["color"]?.let { color ->
                    when (color) {
                        is TextColor -> color
                        is ChatFormatting -> TextColor.fromLegacyFormat(color)
                        is Number -> TextColor.fromRgb(color.toInt())
                        is CharSequence -> TextColor.parseColor(color.toString()).result().orElseThrow {
                            IllegalArgumentException("Could not parse \"$color\" as a text color")
                        }
                        else -> throw IllegalArgumentException("Could not convert type ${color::class.simpleName} to a text color")
                    }
                })
                .withBold(
                    obj.getOrDefault("bold", false) as? Boolean
                        ?: error("Expected \"bold\" key to be a boolean"),
                )
                .withItalic(
                    obj.getOrDefault("italic", false) as? Boolean
                        ?: error("Expected \"italic\" key to be a boolean"),
                )
                .withUnderlined(
                    obj.getOrDefault("underline", false) as? Boolean
                        ?: error("Expected \"underline\" key to be a boolean"),
                )
                .withStrikethrough(
                    obj.getOrDefault("strikethrough", false) as? Boolean
                        ?: error("Expected \"strikethrough\" key to be a boolean"),
                )
                .withObfuscated(
                    obj.getOrDefault("obfuscated", false) as? Boolean
                        ?: error("Expected \"obfuscated\" key to be a boolean"),
                )
                .withClickEvent(makeClickEvent(obj["clickEvent"]))
                .withHoverEvent(makeHoverEvent(obj["hoverEvent"]))
                .withInsertion(
                    when (val insertion = obj["insertion"]) {
                        null -> null
                        is CharSequence -> insertion.toString()
                        else -> error("Expected \"insertion\" key to be a String")
                    },
                )
                .withFont(
                    FontDescription.Resource(
                        when (val font = obj["font"]) {
                            null -> Identifier.withDefaultNamespace("default")
                            is CharSequence -> toIdentifier(font.toString())
                            else -> error("Expected \"font\" key to be a String")
                        },
                    )
                )
        }

        private fun Style.formatCodes() = buildString {
            append("§r")

            color?.let(colorToFormatChar::get)?.run(::append)

            if (isBold) append("§l")
            if (isItalic) append("§o")
            if (isUnderlined) append("§n")
            if (isStrikethrough) append("§m")
            if (isObfuscated) append("§k")
        }

        private fun makeClickEvent(clickEvent: Any?): ClickEvent? {
            if (clickEvent is ClickEvent?) return clickEvent

            require(clickEvent is Map<*, *>) { "Expected \"clickEvent\" key to be an object or ClickEvent" }

            val action = clickEvent["action"]
            val value = clickEvent["value"]

            val clickAction = when (action) {
                is ClickEvent.Action -> action
                is CharSequence -> ClickEvent.Action.valueOf(action.toString().uppercase())
                null -> if (value != null) {
                    error("Cannot set Style's click value without a click action")
                } else {
                    return null
                }
                else -> error("Style.withClickAction() expects a String, ClickEvent.Action, or null, but got ${action::class.simpleName}")
            }

            val clickValue = when (value) {
                null -> null
                is CharSequence -> value.toString().let {
                    if (
                        clickAction == ClickEvent.Action.OPEN_URL &&
                        !it.startsWith("http://") &&
                        !it.startsWith("https://")
                    ) {
                        return@let "http://$it"
                    }
                    it
                }
                else -> error("Expected \"value\" key to be a string")
            }.orEmpty()

            return when (clickAction) {
                ClickEvent.Action.OPEN_URL -> ClickEvent.OpenUrl(URI(clickValue))
                ClickEvent.Action.OPEN_FILE -> ClickEvent.OpenFile(clickValue)
                ClickEvent.Action.RUN_COMMAND -> ClickEvent.RunCommand(clickValue)
                ClickEvent.Action.SUGGEST_COMMAND -> ClickEvent.SuggestCommand(clickValue)
                ClickEvent.Action.CHANGE_PAGE -> clickValue.toIntOrNull()?. let { ClickEvent.ChangePage(it) }
                ClickEvent.Action.COPY_TO_CLIPBOARD -> ClickEvent.CopyToClipboard(clickValue)
                ClickEvent.Action.SHOW_DIALOG -> TODO()
                ClickEvent.Action.CUSTOM -> TODO()
            }
        }

        private fun makeHoverEvent(hoverEvent: Any?): HoverEvent? {
            if (hoverEvent is HoverEvent?) return hoverEvent

            require(hoverEvent is Map<*, *>) { "Expected \"hoverEvent\" key to be an object or HoverEvent" }

            val action = hoverEvent["action"]
            val value = hoverEvent["value"]

            val hoverAction = when (action) {
                is HoverEvent.Action -> action
                is CharSequence -> when (action.toString().uppercase()) {
                    "SHOW_TEXT" -> HoverEvent.Action.SHOW_TEXT
                    "SHOW_ITEM" -> HoverEvent.Action.SHOW_ITEM
                    "SHOW_ENTITY" -> HoverEvent.Action.SHOW_ENTITY
                    else -> throw IllegalStateException("Unknown hover event action \"$action\"")
                }
                null -> if (value != null) {
                    error("Cannot set Style's hover value without a hover action")
                } else {
                    return null
                }
                else -> error("Style.withHoverAction() expects a String, HoverEvent.Action, or null, but got ${action::class.simpleName}")
            }

            if (value == null) return null

            return when (hoverAction) {
                HoverEvent.Action.SHOW_TEXT -> HoverEvent.ShowText(TextComponent(value))
                HoverEvent.Action.SHOW_ITEM -> HoverEvent.ShowItem(parseItemContent(value).item)
                HoverEvent.Action.SHOW_ENTITY -> HoverEvent.ShowEntity(parseEntityContent(value))
            }
        }

        private fun getEventValue(event: HoverEvent): Any {
            return when (event) {
                is HoverEvent.ShowItem -> event.item
                is HoverEvent.ShowText -> event.value
                is HoverEvent.ShowEntity -> event.entity
                else -> error("${event::class} is not of a supported type")
            }
        }

        private fun getEventValue(event: ClickEvent): Any = when (event) {
            is ClickEvent.OpenUrl -> event.uri
            is ClickEvent.OpenFile -> event.file()
            is ClickEvent.RunCommand -> event.command
            is ClickEvent.SuggestCommand -> event.command
            is ClickEvent.ChangePage -> event.page
            is ClickEvent.CopyToClipboard -> event.value
            else -> error("${event::class} is not of a supported type")
        }

        private fun parseItemContent(obj: Any): HoverEvent.ShowItem {
            val stack: ItemStack = when (obj) {
                is HoverEvent.ShowItem -> return obj
                is ItemStack -> obj
                is CharSequence -> BuiltInRegistries.ITEM.getValue(toIdentifier(obj.toString())).defaultInstance
                else -> ItemUtils.getItemStack(obj) ?: error("${obj::class} cannot be parsed as an item HoverEvent")
            }
            //#if MC>=26.1
            return HoverEvent.ShowItem(ItemStackTemplate.fromNonEmptyStack(stack))
            //#else
            //$$return HoverEvent.ShowItem(stack)
            //#endif
        }

        private fun parseEntityContent(obj: Any): HoverEvent.EntityTooltipInfo {
            return when (obj) {
                is Entity -> obj
                is HoverEvent.EntityTooltipInfo -> return obj
                else -> unwrapEntity(obj) ?: error("${obj::class} cannot be parsed as an entity HoverEvent")
            }.let { HoverEvent.EntityTooltipInfo(it.type, it.uuid, it.name) }
        }
    }
}
