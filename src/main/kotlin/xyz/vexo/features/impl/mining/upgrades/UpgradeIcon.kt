package xyz.vexo.features.impl.mining.upgrades

import com.google.common.collect.HashMultimap
import com.mojang.authlib.GameProfile
import com.mojang.authlib.properties.Property
import com.mojang.authlib.properties.PropertyMap
import java.util.UUID
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.DyedItemColor
import net.minecraft.world.item.component.ResolvableProfile
import xyz.vexo.Vexo.mc

/** The item as it looks on Hypixel. Without Hypixel's resource pack some are a similar vanilla item. */
fun CatalogEntry.createIcon(): ItemStack = ItemStack(vanillaItem()).also { stack ->
    itemModel?.let(Identifier::tryParse)?.takeIf(::isModelLoaded)?.let { stack.set(DataComponents.ITEM_MODEL, it) }
    textureValue?.let { stack.set(DataComponents.PROFILE, createProfile(it)) }
    dyedColor?.let { stack.set(DataComponents.DYED_COLOR, DyedItemColor(it)) }
    if (hasGlint) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
}

private fun CatalogEntry.vanillaItem(): Item =
    material?.let(Identifier::tryParse)?.let { BuiltInRegistries.ITEM.getOptional(it).orElse(null) } ?: when (group) {
        "drill" -> Items.PRISMARINE_SHARD
        "gem" -> Items.AMETHYST_SHARD
        "reforge" -> Items.EMERALD
        "drillPart" -> Items.REDSTONE_BLOCK
        else -> Items.PAPER
    }

private fun isModelLoaded(model: Identifier) =
    mc.resourceManager.getResource(Identifier.fromNamespaceAndPath(model.namespace, "items/${model.path}.json")).isPresent

private fun createProfile(skin: String): ResolvableProfile {
    val properties = HashMultimap.create<String, Property>().apply { put("textures", Property("textures", skin)) }
    return ResolvableProfile.createResolved(GameProfile(UUID.randomUUID(), "", PropertyMap(properties)))
}
