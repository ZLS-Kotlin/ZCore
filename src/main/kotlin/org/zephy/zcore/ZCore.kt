package org.zephy.zcore

import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.Options
import net.minecraft.client.player.RemotePlayer
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.TextColor
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.PlayerTeam
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.zip.GZIPInputStream
import java.util.zip.Inflater

//#if MC>=26.2
import kotlin.jvm.optionals.getOrNull
//#endif

object ZCore : ClientModInitializer {
    private val HYPIXEL_REGEX = Regex("^(?:[\\w-]+\\.)?(hypixel\\.net)$")
    private val NON_ASCII_EXCEPT_PEACE_REGEX = Regex("(?!\\u270C)[^\\u0000-\\u007F]")

    data class ServerPlayerEntry(
        val remotePlayer: RemotePlayer,
        val uuid: String,
        val username: String,
        val usernameAndRank: String,
    )

    private class Task(var delay: Int, val callback: () -> Unit)
    private val tasks = mutableListOf<Task>()

    override fun onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register {
            runTasks()
        }
    }

    @JvmStatic
    fun getMinecraft(): Minecraft = Minecraft.getInstance()

    @JvmStatic
    fun getSettings(): Options = getMinecraft().options

    @JvmStatic
    fun getTime(): Long = System.nanoTime() / 1_000_000

    @JvmStatic
    fun isRenderThread(): Boolean = getMinecraft().isSameThread

    @JvmStatic
    @JvmOverloads
    fun scheduleTask(delay: Int = 0, callback: () -> Unit) {
        synchronized(tasks) {
            tasks.add(Task(delay, callback))
        }
    }

    private fun runTasks() {
        val ready = synchronized(tasks) {
            val due = tasks.filter { it.delay-- <= 0 }
            tasks.removeAll(due)
            due
        }
        ready.forEach { getMinecraft().submit(it.callback) }
    }

    @JvmStatic
    fun <T> synchronizedTask(task: () -> T): T {
        val mc = getMinecraft()
        if (mc.isSameThread) return task()

        val latch = CountDownLatch(1)
        var result: Result<T>? = null
        mc.execute {
            result = runCatching(task)
            latch.countDown()
        }
        latch.await()
        return result!!.getOrThrow()
    }

    @JvmStatic
    fun sendMessage(message: String) {
        sendMessage(Component.literal(message))
    }

    @JvmStatic
    fun sendMessage(message: Component) {
        //#if MC<=12111
        //$$getMinecraft().player?.displayClientMessage(message, false)
        //#else
        getMinecraft().player?.sendSystemMessage(message)
        //#endif
    }

    @JvmStatic
    @JvmOverloads
    fun sendPrefixedMessage(prefix: String, message: String, isError: Boolean = false) {
        val start = if (!isError) "§7[§a$prefix§7] " else "§c[$prefix] "
        sendMessage(Component.literal(start + message))
    }

    @JvmStatic
    @JvmOverloads
    fun debug(enabled: Boolean, prefix: String, message: String, error: Throwable? = null) {
        if (!enabled) return
        val text = if (error != null) "$message: ${error.message}" else message
        getMinecraft().execute {
            sendMessage("§7[$prefix] §c$text")
        }
    }

    @JvmStatic
    fun isOnHypixel(): Boolean {
        val ip = getMinecraft().currentServer?.ip ?: return false
        return HYPIXEL_REGEX.matches(ip.substringBefore(':').trim().lowercase())
    }

    @JvmStatic
    fun getScoreboardTitle(): String {
        val objective = getMinecraft().level?.scoreboard?.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return ""
        return TextComponent(objective.displayName).formattedText
    }

    @JvmStatic
    fun isOnSkyblock(): Boolean {
        val title = TextUtils.removeFormatting(getScoreboardTitle()).lowercase()
        return isOnHypixel() && ("skiblock" in title || "skyblock" in title)
    }

    @JvmStatic
    fun getOpenedInventoryName(): String? {
        //#if MC<26.2
        //$$val screen = getMinecraft().screen
        //#else
        val screen = getMinecraft().gui.screen()
        //#endif
        return screen?.title?.string
    }

    @JvmStatic
    fun getUnformattedScoreboardLines(): List<String> {
        val scoreboard = getMinecraft().level?.scoreboard ?: return emptyList()
        val objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return emptyList()

        val entries = scoreboard.listPlayerScores(objective).map { entry ->
            val team = scoreboard.getPlayersTeam(entry.owner())
            val ownerComponent: Component = TextComponent(entry.display() ?: entry.owner())
            val formatted = TextComponent(PlayerTeam.formatNameForTeam(team, ownerComponent)).formattedText
            entry.value() to formatted
        }.sortedWith(
            compareBy<Pair<Int, String>> { it.first }
                .thenByDescending { it.second.lowercase() },
        )

        return entries.map { (_, formatted) ->
            TextUtils.removeFormatting(formatted).trim().replace(NON_ASCII_EXCEPT_PEACE_REGEX, "")
        }
    }

    @JvmStatic
    fun checkIfOnIslandFromScoreboardLines(scoreboardLines: List<String>?, islandName: String): Boolean {
        if (scoreboardLines == null) return false
        return scoreboardLines.any { islandName in it }
    }

    @JvmStatic
    fun checkIfOnIsland(islandName: String): Boolean =
        checkIfOnIslandFromScoreboardLines(getUnformattedScoreboardLines(), islandName)

    @JvmStatic
    fun normalizePlayerUUID(uuid: Any): String =
        uuid.toString().replace("-", "").lowercase()

    @JvmStatic
    fun getServerPlayerList(): List<ServerPlayerEntry> {
        val mc = getMinecraft()
        val connection = mc.connection ?: return emptyList()
        val level = mc.level ?: return emptyList()
        val teams = level.scoreboard.playerTeams
        val result = ArrayList<ServerPlayerEntry>()

        for (team in teams) {
            val teamPrefix = TextComponent(team.playerPrefix)
            val teamSuffix = TextComponent(team.playerSuffix)
            //#if MC<26.2
            //$$val teamColor: TextColor? = TextColor.fromLegacyFormat(team.color)
            //#else
            val teamColor: TextColor? = team.color.getOrNull()?.textColor()
            //#endif

            for (player in team.players) {
                val info = connection.getPlayerInfo(player) ?: continue
                val profile = info.profile
                val playerName = profile.name()
                val playerUUID = normalizePlayerUUID(profile.id())

                val displayName = if (teamColor != null) {
                    TextComponent(mapOf("text" to playerName, "color" to teamColor))
                } else {
                    TextComponent(playerName)
                }

                val remotePlayer = RemotePlayer(level, profile)
                val formattedName = teamPrefix.withText(displayName).withText(teamSuffix)

                result.add(
                    ServerPlayerEntry(
                        remotePlayer = remotePlayer,
                        uuid = playerUUID,
                        username = displayName.unformattedText,
                        usernameAndRank = formattedName.formattedText,
                    ),
                )
            }
        }
        return result
    }

    @JvmStatic
    fun isModLoaded(modId: String): Boolean = FabricLoader.getInstance().isModLoaded(modId)

    @JvmStatic
    fun getInstalledModList(): List<String> = FabricLoader.getInstance().allMods.map { it.metadata.id }

    @JvmStatic
    fun getInstalledModVersion(modId: String): String? =
        FabricLoader.getInstance().getModContainer(modId).orElse(null)?.metadata?.version?.friendlyString

    @JvmStatic
    fun gzipDecompress(bytes: ByteArray): String =
        GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes().toString(StandardCharsets.UTF_8) }

    @JvmStatic
    fun deflateDecompress(base64String: String): String {
        val compressed = Base64.getDecoder().decode(base64String)
        val inflater = Inflater()
        inflater.setInput(compressed)
        val out = ByteArrayOutputStream(compressed.size * 3)
        val buffer = ByteArray(4096)
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0 && inflater.needsInput()) break
                out.write(buffer, 0, count)
            }
        } finally {
            inflater.end()
        }
        return out.toByteArray().toString(StandardCharsets.UTF_8)
    }

    @JvmStatic
    @JvmOverloads
    fun base64Decode(str: String, loop: Int = 1): String {
        var current = str
        val decoder = Base64.getDecoder()
        repeat(loop) {
            current = String(decoder.decode(current), StandardCharsets.UTF_8)
        }
        return current
    }

    @JvmStatic
    fun base64Encode(str: String): String =
        Base64.getEncoder().encodeToString(str.toByteArray(StandardCharsets.UTF_8))

    @JvmStatic
    fun numberToByte(n: Int): Int = if (n > 127) n - 256 else n

    @JvmStatic
    fun stringToBytes(str: String): ByteArray = str.toByteArray(StandardCharsets.UTF_8)

    @JvmStatic
    fun bytesToString(bytes: ByteArray, offset: Int, length: Int): String =
        String(bytes, offset, length, StandardCharsets.UTF_8)
}
