package org.zephy.zcore

import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.ByteArrayTag
import net.minecraft.nbt.ByteTag
import net.minecraft.nbt.CollectionTag
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.DoubleTag
import net.minecraft.nbt.FloatTag
import net.minecraft.nbt.IntArrayTag
import net.minecraft.nbt.IntTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.LongArrayTag
import net.minecraft.nbt.LongTag
import net.minecraft.nbt.ShortTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomData
import java.lang.reflect.Method
import java.util.Base64
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object ItemUtils {
    private val unwrapMethods = ConcurrentHashMap<Class<*>, Any>()
    private val NO_METHOD = Any()

    private class UUIDMemo(val customData: CustomData?, val uuid: String?)
    private val uuidMemo = WeakHashMap<ItemStack, UUIDMemo>()

    private class HashMemo(val customData: CustomData?, val count: Int, val hash: Int)
    private val hashMemo = WeakHashMap<ItemStack, HashMemo>()

    @JvmField
    val HELMET_NAMES: Set<String> = linkedSetOf(
        "hat", "helmet", "mask", "crown", "head", "heart", "fedora", "goggles", "cap", "tophat",
        "velvet_top_hat", "velvet top hat", "leather cap", "leather helmet", "leather_helmet", "minecraft:leather_helmet",
    )

    @JvmField
    val CHESTPLATE_NAMES: Set<String> = linkedSetOf(
        "chest", "chestplate", "jacket", "tunic", "shirt", "cashmere_jacket", "cashmere jacket",
        "leather tunic", "leather chestplate", "leather_chestplate", "minecraft:leather_chestplate",
    )

    @JvmField
    val LEGGINGS_NAMES: Set<String> = linkedSetOf(
        "leggings", "pants", "trousers", "legs", "legging", "leg", "satin_trousers", "satin trousers",
        "leather trousers", "leather pants", "leather leggings", "leather_leggings", "minecraft:leather_leggings",
    )

    @JvmField
    val BOOTS_NAMES: Set<String> = linkedSetOf(
        "boots", "shoes", "shoe", "boot", "oxford_shoes", "oxford shoes",
        "leather shoes", "leather boots", "leather_boots", "minecraft:leather_boots",
    )

    @JvmField
    val LEATHER_ARMOR_NAMES: Set<String> = linkedSetOf(
        "leather cap", "leather helmet", "leather_helmet", "minecraft:leather_helmet",
        "leather tunic", "leather chestplate", "leather_chestplate", "minecraft:leather_chestplate",
        "leather trousers", "leather pants", "leather leggings", "leather_leggings", "minecraft:leather_leggings",
        "leather shoes", "leather boots", "leather_boots", "minecraft:leather_boots",
    )

    @JvmField
    val MODERN_ITEM_ID_TO_REGISTRY_NAME: Map<Int, String> = mapOf(
        1 to "minecraft:stone",
        2 to "minecraft:grass",
        3 to "minecraft:dirt",
        4 to "minecraft:cobblestone",
        5 to "minecraft:planks",
        6 to "minecraft:sapling",
        7 to "minecraft:bedrock",
        8 to "minecraft:flowing_water",
        9 to "minecraft:water",
        10 to "minecraft:flowing_lava",
        11 to "minecraft:lava",
        12 to "minecraft:sand",
        13 to "minecraft:gravel",
        14 to "minecraft:gold_ore",
        15 to "minecraft:iron_ore",
        16 to "minecraft:coal_ore",
        17 to "minecraft:log",
        18 to "minecraft:leaves",
        19 to "minecraft:sponge",
        20 to "minecraft:glass",
        21 to "minecraft:lapis_ore",
        22 to "minecraft:lapis_block",
        23 to "minecraft:dispenser",
        24 to "minecraft:sandstone",
        25 to "minecraft:noteblock",
        27 to "minecraft:golden_rail",
        28 to "minecraft:detector_rail",
        29 to "minecraft:sticky_piston",
        30 to "minecraft:web",
        31 to "minecraft:tallgrass",
        32 to "minecraft:deadbush",
        33 to "minecraft:piston",
        35 to "minecraft:wool",
        37 to "minecraft:yellow_flower",
        38 to "minecraft:red_flower",
        39 to "minecraft:brown_mushroom",
        40 to "minecraft:red_mushroom",
        41 to "minecraft:gold_block",
        42 to "minecraft:iron_block",
        43 to "minecraft:double_stone_slab",
        44 to "minecraft:stone_slab",
        45 to "minecraft:brick_block",
        46 to "minecraft:tnt",
        47 to "minecraft:bookshelf",
        48 to "minecraft:mossy_cobblestone",
        49 to "minecraft:obsidian",
        50 to "minecraft:torch",
        51 to "minecraft:fire",
        52 to "minecraft:mob_spawner",
        53 to "minecraft:oak_stairs",
        54 to "minecraft:chest",
        56 to "minecraft:diamond_ore",
        57 to "minecraft:diamond_block",
        58 to "minecraft:crafting_table",
        60 to "minecraft:farmland",
        61 to "minecraft:furnace",
        62 to "minecraft:lit_furnace",
        65 to "minecraft:ladder",
        66 to "minecraft:rail",
        67 to "minecraft:stone_stairs",
        69 to "minecraft:lever",
        70 to "minecraft:stone_pressure_plate",
        72 to "minecraft:wooden_pressure_plate",
        73 to "minecraft:redstone_ore",
        76 to "minecraft:redstone_torch",
        77 to "minecraft:stone_button",
        78 to "minecraft:snow_layer",
        79 to "minecraft:ice",
        80 to "minecraft:snow",
        81 to "minecraft:cactus",
        82 to "minecraft:clay",
        84 to "minecraft:jukebox",
        85 to "minecraft:fence",
        86 to "minecraft:pumpkin",
        87 to "minecraft:netherrack",
        88 to "minecraft:soul_sand",
        89 to "minecraft:glowstone",
        90 to "minecraft:portal",
        91 to "minecraft:lit_pumpkin",
        95 to "minecraft:stained_glass",
        96 to "minecraft:trapdoor",
        97 to "minecraft:monster_egg",
        98 to "minecraft:stonebrick",
        99 to "minecraft:brown_mushroom_block",
        100 to "minecraft:red_mushroom_block",
        101 to "minecraft:iron_bars",
        102 to "minecraft:glass_pane",
        103 to "minecraft:melon_block",
        106 to "minecraft:vine",
        107 to "minecraft:fence_gate",
        108 to "minecraft:brick_stairs",
        109 to "minecraft:stone_brick_stairs",
        110 to "minecraft:mycelium",
        111 to "minecraft:waterlily",
        112 to "minecraft:nether_brick",
        113 to "minecraft:nether_brick_fence",
        114 to "minecraft:nether_brick_stairs",
        116 to "minecraft:enchanting_table",
        119 to "minecraft:end_portal",
        120 to "minecraft:end_portal_frame",
        121 to "minecraft:end_stone",
        122 to "minecraft:dragon_egg",
        123 to "minecraft:redstone_lamp",
        125 to "minecraft:double_wooden_slab",
        126 to "minecraft:wooden_slab",
        127 to "minecraft:cocoa",
        128 to "minecraft:sandstone_stairs",
        129 to "minecraft:emerald_ore",
        130 to "minecraft:ender_chest",
        131 to "minecraft:tripwire_hook",
        133 to "minecraft:emerald_block",
        134 to "minecraft:spruce_stairs",
        135 to "minecraft:birch_stairs",
        136 to "minecraft:jungle_stairs",
        137 to "minecraft:command_block",
        138 to "minecraft:beacon",
        139 to "minecraft:cobblestone_wall",
        141 to "minecraft:carrots",
        142 to "minecraft:potatoes",
        143 to "minecraft:wooden_button",
        145 to "minecraft:anvil",
        146 to "minecraft:trapped_chest",
        147 to "minecraft:light_weighted_pressure_plate",
        148 to "minecraft:heavy_weighted_pressure_plate",
        151 to "minecraft:daylight_detector",
        152 to "minecraft:redstone_block",
        153 to "minecraft:quartz_ore",
        154 to "minecraft:hopper",
        155 to "minecraft:quartz_block",
        156 to "minecraft:quartz_stairs",
        157 to "minecraft:activator_rail",
        158 to "minecraft:dropper",
        159 to "minecraft:stained_hardened_clay",
        160 to "minecraft:stained_glass_pane",
        161 to "minecraft:leaves2",
        162 to "minecraft:log2",
        163 to "minecraft:acacia_stairs",
        164 to "minecraft:dark_oak_stairs",
        165 to "minecraft:slime",
        166 to "minecraft:barrier",
        167 to "minecraft:iron_trapdoor",
        168 to "minecraft:prismarine",
        169 to "minecraft:sea_lantern",
        170 to "minecraft:hay_block",
        171 to "minecraft:carpet",
        172 to "minecraft:hardened_clay",
        173 to "minecraft:coal_block",
        174 to "minecraft:packed_ice",
        175 to "minecraft:double_plant",
        179 to "minecraft:red_sandstone",
        180 to "minecraft:red_sandstone_stairs",
        181 to "minecraft:double_stone_slab2",
        182 to "minecraft:stone_slab2",
        183 to "minecraft:spruce_fence_gate",
        184 to "minecraft:birch_fence_gate",
        185 to "minecraft:jungle_fence_gate",
        186 to "minecraft:dark_oak_fence_gate",
        187 to "minecraft:acacia_fence_gate",
        188 to "minecraft:spruce_fence",
        189 to "minecraft:birch_fence",
        190 to "minecraft:jungle_fence",
        191 to "minecraft:dark_oak_fence",
        192 to "minecraft:acacia_fence",
        256 to "minecraft:iron_shovel",
        257 to "minecraft:iron_pickaxe",
        258 to "minecraft:iron_axe",
        259 to "minecraft:flint_and_steel",
        260 to "minecraft:apple",
        261 to "minecraft:bow",
        262 to "minecraft:arrow",
        263 to "minecraft:coal",
        264 to "minecraft:diamond",
        265 to "minecraft:iron_ingot",
        266 to "minecraft:gold_ingot",
        267 to "minecraft:iron_sword",
        268 to "minecraft:wooden_sword",
        269 to "minecraft:wooden_shovel",
        270 to "minecraft:wooden_pickaxe",
        271 to "minecraft:wooden_axe",
        272 to "minecraft:stone_sword",
        273 to "minecraft:stone_shovel",
        274 to "minecraft:stone_pickaxe",
        275 to "minecraft:stone_axe",
        276 to "minecraft:diamond_sword",
        277 to "minecraft:diamond_shovel",
        278 to "minecraft:diamond_pickaxe",
        279 to "minecraft:diamond_axe",
        280 to "minecraft:stick",
        281 to "minecraft:bowl",
        282 to "minecraft:mushroom_stew",
        283 to "minecraft:golden_sword",
        284 to "minecraft:golden_shovel",
        285 to "minecraft:golden_pickaxe",
        286 to "minecraft:golden_axe",
        287 to "minecraft:string",
        288 to "minecraft:feather",
        289 to "minecraft:gunpowder",
        290 to "minecraft:wooden_hoe",
        291 to "minecraft:stone_hoe",
        292 to "minecraft:iron_hoe",
        293 to "minecraft:diamond_hoe",
        294 to "minecraft:golden_hoe",
        295 to "minecraft:wheat_seeds",
        296 to "minecraft:wheat",
        297 to "minecraft:bread",
        298 to "minecraft:leather_helmet",
        299 to "minecraft:leather_chestplate",
        300 to "minecraft:leather_leggings",
        301 to "minecraft:leather_boots",
        302 to "minecraft:chainmail_helmet",
        303 to "minecraft:chainmail_chestplate",
        304 to "minecraft:chainmail_leggings",
        305 to "minecraft:chainmail_boots",
        306 to "minecraft:iron_helmet",
        307 to "minecraft:iron_chestplate",
        308 to "minecraft:iron_leggings",
        309 to "minecraft:iron_boots",
        310 to "minecraft:diamond_helmet",
        311 to "minecraft:diamond_chestplate",
        312 to "minecraft:diamond_leggings",
        313 to "minecraft:diamond_boots",
        314 to "minecraft:golden_helmet",
        315 to "minecraft:golden_chestplate",
        316 to "minecraft:golden_leggings",
        317 to "minecraft:golden_boots",
        318 to "minecraft:flint",
        319 to "minecraft:porkchop",
        320 to "minecraft:cooked_porkchop",
        321 to "minecraft:painting",
        322 to "minecraft:golden_apple",
        323 to "minecraft:sign",
        324 to "minecraft:wooden_door",
        325 to "minecraft:bucket",
        326 to "minecraft:water_bucket",
        327 to "minecraft:lava_bucket",
        328 to "minecraft:minecart",
        329 to "minecraft:saddle",
        330 to "minecraft:iron_door",
        331 to "minecraft:redstone",
        332 to "minecraft:snowball",
        333 to "minecraft:boat",
        334 to "minecraft:leather",
        335 to "minecraft:milk_bucket",
        336 to "minecraft:brick",
        337 to "minecraft:clay_ball",
        338 to "minecraft:reeds",
        339 to "minecraft:paper",
        340 to "minecraft:book",
        341 to "minecraft:slime_ball",
        342 to "minecraft:chest_minecart",
        343 to "minecraft:furnace_minecart",
        344 to "minecraft:egg",
        345 to "minecraft:compass",
        346 to "minecraft:fishing_rod",
        347 to "minecraft:clock",
        348 to "minecraft:glowstone_dust",
        349 to "minecraft:fish",
        350 to "minecraft:cooked_fish",
        351 to "minecraft:dye",
        352 to "minecraft:bone",
        353 to "minecraft:sugar",
        354 to "minecraft:cake",
        355 to "minecraft:bed",
        356 to "minecraft:repeater",
        357 to "minecraft:cookie",
        358 to "minecraft:filled_map",
        359 to "minecraft:shears",
        360 to "minecraft:melon",
        361 to "minecraft:pumpkin_seeds",
        362 to "minecraft:melon_seeds",
        363 to "minecraft:beef",
        364 to "minecraft:cooked_beef",
        365 to "minecraft:chicken",
        366 to "minecraft:cooked_chicken",
        367 to "minecraft:rotten_flesh",
        368 to "minecraft:ender_pearl",
        369 to "minecraft:blaze_rod",
        370 to "minecraft:ghast_tear",
        371 to "minecraft:gold_nugget",
        372 to "minecraft:nether_wart",
        373 to "minecraft:potion",
        374 to "minecraft:glass_bottle",
        375 to "minecraft:spider_eye",
        376 to "minecraft:fermented_spider_eye",
        377 to "minecraft:blaze_powder",
        378 to "minecraft:magma_cream",
        379 to "minecraft:brewing_stand",
        380 to "minecraft:cauldron",
        381 to "minecraft:ender_eye",
        382 to "minecraft:speckled_melon",
        383 to "minecraft:spawn_egg",
        384 to "minecraft:experience_bottle",
        385 to "minecraft:fire_charge",
        386 to "minecraft:writable_book",
        387 to "minecraft:written_book",
        388 to "minecraft:emerald",
        389 to "minecraft:item_frame",
        390 to "minecraft:flower_pot",
        391 to "minecraft:carrot",
        392 to "minecraft:potato",
        393 to "minecraft:baked_potato",
        394 to "minecraft:poisonous_potato",
        395 to "minecraft:map",
        396 to "minecraft:golden_carrot",
        397 to "minecraft:skull",
        398 to "minecraft:carrot_on_a_stick",
        399 to "minecraft:nether_star",
        400 to "minecraft:pumpkin_pie",
        401 to "minecraft:fireworks",
        402 to "minecraft:firework_charge",
        403 to "minecraft:enchanted_book",
        404 to "minecraft:comparator",
        405 to "minecraft:netherbrick",
        406 to "minecraft:quartz",
        407 to "minecraft:tnt_minecart",
        408 to "minecraft:hopper_minecart",
        409 to "minecraft:prismarine_shard",
        410 to "minecraft:prismarine_crystals",
        411 to "minecraft:rabbit",
        412 to "minecraft:cooked_rabbit",
        413 to "minecraft:rabbit_stew",
        414 to "minecraft:rabbit_foot",
        415 to "minecraft:rabbit_hide",
        416 to "minecraft:armor_stand",
        417 to "minecraft:iron_horse_armor",
        418 to "minecraft:golden_horse_armor",
        419 to "minecraft:diamond_horse_armor",
        420 to "minecraft:lead",
        421 to "minecraft:name_tag",
        422 to "minecraft:command_block_minecart",
        423 to "minecraft:mutton",
        424 to "minecraft:cooked_mutton",
        425 to "minecraft:banner",
        427 to "minecraft:spruce_door",
        428 to "minecraft:birch_door",
        429 to "minecraft:jungle_door",
        430 to "minecraft:acacia_door",
        431 to "minecraft:dark_oak_door",
        2256 to "minecraft:record_13",
        2257 to "minecraft:record_cat",
        2258 to "minecraft:record_blocks",
        2259 to "minecraft:record_chirp",
        2260 to "minecraft:record_far",
        2261 to "minecraft:record_mall",
        2262 to "minecraft:record_mellohi",
        2263 to "minecraft:record_stal",
        2264 to "minecraft:record_strad",
        2265 to "minecraft:record_ward",
        2266 to "minecraft:record_11",
        2267 to "minecraft:record_wait",
    )

    private val MODERN_REGISTRY_NAME_SET: Set<String> = MODERN_ITEM_ID_TO_REGISTRY_NAME.values.toHashSet()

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
    fun getCustomNBT(item: Any?): CompoundTag? =
        getItemStack(item)?.get(DataComponents.CUSTOM_DATA)?.copyTag()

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
    fun clearSkyblockUUIDCache() {
        synchronized(uuidMemo) { uuidMemo.clear() }
        synchronized(hashMemo) { hashMemo.clear() }
    }

    @JvmStatic
    fun getItemStackHash(item: Any?): Int? {
        val itemStack = getItemStack(item) ?: return null
        val customData = itemStack.get(DataComponents.CUSTOM_DATA)
        val count = itemStack.count
        synchronized(hashMemo) {
            hashMemo[itemStack]?.let { if (it.customData === customData && it.count == count) return it.hash }
        }
        var h = itemStack.item.hashCode()
        h = 31 * h + count
        h = 31 * h + (customData?.hashCode() ?: 0)
        synchronized(hashMemo) {
            hashMemo[itemStack] = HashMemo(customData, count, h)
        }
        return h
    }

    @JvmStatic
    fun getItemStackName(item: Any?): TextComponent {
        val itemStack = getItemStack(item) ?: return TextComponent()
        return TextComponent(itemStack.hoverName)
    }

    @JvmStatic
    fun setItemStackName(item: Any?, name: Any?) {
        val itemStack = getItemStack(item) ?: return
        itemStack.set(DataComponents.CUSTOM_NAME, if (name == null) TextComponent() else TextComponent(name))
    }

    @JvmStatic
    fun getItemStackLore(item: Any?): List<TextComponent> {
        val itemStack = getItemStack(item) ?: return emptyList()
        val lore = itemStack.get(DataComponents.LORE)?.lines() ?: return emptyList()
        return lore.map { TextComponent(it) }
    }

    @JvmStatic
    fun getLeatherArmorColorInt(item: Any?): Int? =
        getItemStack(item)?.get(DataComponents.DYED_COLOR)?.rgb

    @JvmStatic
    fun isLeatherArmor(item: Any?): Boolean {
        val mcItem = getItemStack(item)?.item ?: return false
        return mcItem == Items.LEATHER_HELMET ||
            mcItem == Items.LEATHER_CHESTPLATE ||
            mcItem == Items.LEATHER_LEGGINGS ||
            mcItem == Items.LEATHER_BOOTS
    }

    @JvmStatic
    fun getItemStackRegistryName(item: Any?): String =
        getItemStack(item)?.item?.toString() ?: "minecraft:air"

    @JvmStatic
    fun getModernItemIDRegistryName(itemID: Any?): String {
        if (itemID == null) return "minecraft:air"
        if (itemID is CharSequence) {
            val s = itemID.toString()
            if (s in MODERN_REGISTRY_NAME_SET) return s
            val asInt = s.toIntOrNull()
            if (asInt != null) return MODERN_ITEM_ID_TO_REGISTRY_NAME[asInt] ?: "minecraft:air"
            return "minecraft:air"
        }
        if (itemID is Number) {
            return MODERN_ITEM_ID_TO_REGISTRY_NAME[itemID.toInt()] ?: "minecraft:air"
        }
        return "minecraft:air"
    }

    @JvmStatic
    fun getValueOfNBTTag(tag: Tag?): Any? = nbtToPlain(tag)

    @JvmStatic
    fun getReadableNBTDump(tag: CompoundTag?): Map<String, Any?> = compoundToPlain(tag)

    private fun nbtToPlain(tag: Tag?): Any? = when (tag) {
        null -> null
        is ByteArrayTag -> Base64.getEncoder().encodeToString(tag.asByteArray)
        is IntArrayTag -> tag.asIntArray.map { it.toDouble() }
        is LongArrayTag -> tag.asLongArray.map { it.toDouble() }
        is ByteTag -> tag.byteValue().toDouble()
        is ShortTag -> tag.shortValue().toDouble()
        is IntTag -> tag.intValue().toDouble()
        is LongTag -> tag.longValue().toDouble()
        is FloatTag -> tag.floatValue().toDouble()
        is DoubleTag -> tag.doubleValue()
        is StringTag -> tag.value()
        is CompoundTag -> compoundToPlain(tag)
        is CollectionTag -> {
            val list = ArrayList<Any?>(tag.size())
            for (i in 0 until tag.size()) {
                list.add(nbtToPlain(tag.get(i)))
            }
            list
        }
        else -> throw IllegalArgumentException("GetValueOfNBTTag - Unsupported NBT type ${tag.javaClass.name}")
    }

    private fun compoundToPlain(tag: CompoundTag?): LinkedHashMap<String, Any?> {
        if (tag == null) return LinkedHashMap()
        val map = LinkedHashMap<String, Any?>(tag.size())
        for (k in tag.keySet()) {
            map[k] = nbtToPlain(tag.get(k))
        }
        return map
    }

    @JvmStatic
    fun objectToNBTTag(v: Any?): Tag? {
        if (v == null) return null
        return when (v) {
            is Tag -> v
            is CharSequence -> StringTag.valueOf(v.toString())
            is Boolean -> ByteTag.valueOf(if (v) 1.toByte() else 0.toByte())
            is Number -> {
                val d = v.toDouble()
                if (d % 1.0 != 0.0 || !d.isFinite()) {
                    DoubleTag.valueOf(d)
                } else if (abs(d) <= Int.MAX_VALUE) {
                    IntTag.valueOf(d.toInt())
                } else {
                    LongTag.valueOf(d.toLong())
                }
            }
            is Array<*> -> ListTag().apply {
                for (e in v) {
                    objectToNBTTag(e)?.let(::add)
                }
            }
            is Iterable<*> -> ListTag().apply {
                for (e in v) {
                    objectToNBTTag(e)?.let(::add)
                }
            }
            is Map<*, *> -> CompoundTag().apply {
                for ((k, value) in v) {
                    if (k == null) continue
                    objectToNBTTag(value)?.let { put(k.toString(), it) }
                }
            }
            else -> null
        }
    }

    @JvmStatic
    fun getItemStackNBTObject(item: Any?): Map<String, Any?>? {
        val itemStack = getItemStack(item) ?: return null
        if (itemStack.isEmpty) return null

        val finalMap = LinkedHashMap<String, Any?>()
        val itemID = getItemStackRegistryName(itemStack)
        val customNBT = itemStack.get(DataComponents.CUSTOM_DATA)?.copyTag()

        val loreLines = itemStack.get(DataComponents.LORE)?.lines()?.map { TextComponent(it).formattedText } ?: emptyList()

        val customNameComponent = itemStack.get(DataComponents.CUSTOM_NAME)
        val itemName = if (customNameComponent == null) {
            itemStack.get(DataComponents.ITEM_NAME)?.let { TextComponent(it).formattedText }
        } else {
            TextComponent(customNameComponent).formattedText
        }

        val dyedColorInt = if (isLeatherArmor(itemStack)) getLeatherArmorColorInt(itemStack) else null

        finalMap["id"] = itemID
        if (customNBT != null) {
            finalMap["ExtraAttributes"] = compoundToPlain(customNBT)
        }
        if (loreLines.isNotEmpty() || dyedColorInt != null || !itemName.isNullOrEmpty()) {
            val display = LinkedHashMap<String, Any?>()
            if (loreLines.isNotEmpty()) display["Lore"] = loreLines
            if (!itemName.isNullOrEmpty()) display["Name"] = itemName
            if (dyedColorInt != null) display["color"] = dyedColorInt.toDouble()
            finalMap["display"] = display
        }

        return finalMap
    }

    @JvmStatic
    fun convertNBTToNBTObject(itemNBT: CompoundTag?): Map<String, Any?>? {
        if (itemNBT == null) return null

        val finalMap = LinkedHashMap<String, Any?>()
        val itemID = getModernItemIDRegistryName(itemNBT.getShort("id").orElse(null))
        val root = if (itemNBT.contains("tag")) itemNBT.getCompound("tag").orElse(itemNBT) else itemNBT

        val customNBT = if (root.contains("ExtraAttributes")) root.get("ExtraAttributes") else null
        val loreLines = ArrayList<String>()
        var itemName: String? = null
        var dyedColorInt: Int? = null

        val displayTag = root.getCompound("display").orElse(null)
        if (displayTag != null) {
            displayTag.getList("Lore").orElse(null)?.let { loreList ->
                for (i in 0 until loreList.size) {
                    loreList.getString(i).orElse(null)?.let(loreLines::add)
                }
            }
            if (displayTag.contains("Name")) {
                itemName = displayTag.getString("Name").orElse(null)
            }
            if (displayTag.contains("color")) {
                dyedColorInt = displayTag.getInt("color").orElse(null)
            }
        }

        finalMap["id"] = itemID
        if (customNBT != null) finalMap["ExtraAttributes"] = nbtToPlain(customNBT)
        if (loreLines.isNotEmpty() || dyedColorInt != null || !itemName.isNullOrEmpty()) {
            val display = LinkedHashMap<String, Any?>()
            if (loreLines.isNotEmpty()) display["Lore"] = loreLines
            if (!itemName.isNullOrEmpty()) display["Name"] = itemName
            if (dyedColorInt != null) display["color"] = dyedColorInt.toDouble()
            finalMap["display"] = display
        }

        return finalMap
    }

    @JvmStatic
    fun isLeatherArmorType(itemType: String?): Boolean = itemType != null && itemType in LEATHER_ARMOR_NAMES

    @JvmStatic
    fun getArmorType(itemName: String?): String? {
        if (itemName == null) return null
        val normalized = TextUtils.removeFormatting(itemName).lowercase().trim()
        return when {
            normalized in HELMET_NAMES -> "helmet"
            normalized in CHESTPLATE_NAMES -> "chestplate"
            normalized in LEGGINGS_NAMES -> "leggings"
            normalized in BOOTS_NAMES -> "boots"
            else -> null
        }
    }

    @JvmStatic
    fun getArmorIndex(armorType: String?): Int? = when (armorType) {
        "helmet" -> 0
        "chestplate" -> 1
        "leggings" -> 2
        "boots" -> 3
        else -> null
    }
}
