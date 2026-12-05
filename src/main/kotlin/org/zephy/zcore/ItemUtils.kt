package org.zephy.zcore

import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import java.lang.reflect.Method
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap

object ItemUtils {
    private val unwrapMethods = ConcurrentHashMap<Class<*>, Any>()
    private val NO_METHOD = Any()

    private class UUIDMemo(val customData: CustomData?, val uuid: String?)
    private val uuidMemo = WeakHashMap<ItemStack, UUIDMemo>()

    @JvmStatic
    fun getItemStack(item: Any?): ItemStack? {
        if (item == null) return null
        if (item is ItemStack) return item

        val method = unwrapMethods.computeIfAbsent(item.javaClass) { clazz ->
            listOf("getMcValue", "toMC", "getItemStack").firstNotNullOfOrNull { name ->
                runCatching { clazz.getMethod(name) }.getOrNull()
                    ?.takeIf { ItemStack::class.java.isAssignableFrom(it.returnType) }
            } ?: NO_METHOD
        }
        if (method !is Method) return null
        return runCatching { method.invoke(item) as? ItemStack }.getOrNull()
    }

    @JvmStatic
    fun getCustomData(item: Any?): CompoundTag =
        getItemStack(item)?.get(DataComponents.CUSTOM_DATA)?.copyTag() ?: CompoundTag()

    @JvmStatic
    fun setCustomData(item: Any?, tag: CompoundTag) {
        getItemStack(item)?.set(DataComponents.CUSTOM_DATA, CustomData.of(tag))
    }

    @JvmStatic
    fun getSkyblockItemUUID(item: Any?): String? {
        val itemStack = getItemStack(item) ?: return null
        val customData = itemStack.get(DataComponents.CUSTOM_DATA)
        synchronized(uuidMemo) {
            uuidMemo[itemStack]?.let { if (it.customData === customData) return it.uuid }
        }
        val uuid = customData?.copyTag()?.getString("uuid")?.orElse(null)
        synchronized(uuidMemo) {
            uuidMemo[itemStack] = UUIDMemo(customData, uuid)
        }
        return uuid
    }

    @JvmStatic
    fun clearSkyblockUUIDCache() = synchronized(uuidMemo) { uuidMemo.clear() }

    @JvmStatic
    fun getItemStackName(item: Any?): TextComponent {
        val itemStack = getItemStack(item) ?: return TextComponent()
        return TextComponent(itemStack.hoverName)
    }

    @JvmStatic
    fun getItemStackLore(item: Any?): List<TextComponent> {
        val itemStack = getItemStack(item) ?: return emptyList()
        val lore = itemStack.get(DataComponents.LORE)?.lines() ?: return emptyList()
        return lore.map { TextComponent(it) }
    }
}
