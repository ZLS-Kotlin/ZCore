package org.zephy.zcore

import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.Options
import net.minecraft.network.chat.Component
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.zip.GZIPInputStream
import java.util.zip.Inflater

object ZCore : ClientModInitializer {
    private val HYPIXEL_REGEX = Regex("^(?:[\\w-]+\\.)?(hypixel\\.net)$")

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
    fun isModLoaded(modId: String): Boolean = FabricLoader.getInstance().isModLoaded(modId)

    @JvmStatic
    fun getInstalledModList(): List<String> = FabricLoader.getInstance().allMods.map { it.metadata.id }

    @JvmStatic
    fun getInstalledModVersion(modId: String): String? =
        FabricLoader.getInstance().getModContainer(modId).orElse(null)?.metadata?.version?.friendlyString

    @JvmStatic
    fun gzipDecompress(bytes: ByteArray): String =
        GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes().toString(Charsets.UTF_8) }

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
        return out.toByteArray().toString(Charsets.UTF_8)
    }
}
