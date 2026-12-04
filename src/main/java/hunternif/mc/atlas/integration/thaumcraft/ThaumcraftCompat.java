package hunternif.mc.atlas.integration.thaumcraft;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import hunternif.mc.atlas.AntiqueAtlasMod;
import hunternif.mc.atlas.item.ItemAtlas;
import hunternif.mc.atlas.item.ItemEmptyAtlas;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.oredict.OreDictionary;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.ShapedArcaneRecipe;
import thaumcraft.api.research.ResearchItem;
import thaumcraft.api.research.ResearchPage;

public final class ThaumcraftCompat {
    public static ItemAtlas atlas;
    public static ItemEmptyAtlas emptyAtlas;

    private ThaumcraftCompat() {}

    public static void preInit() {
        if (!Loader.isModLoaded("Thaumcraft")) return;
        atlas = new ItemAtlas(AntiqueAtlasMod.settings);
        atlas.setUnlocalizedName("magicAtlas");
        emptyAtlas = new ItemEmptyAtlas(atlas);
        emptyAtlas.setUnlocalizedName("emptyMagicAtlas").setCreativeTab(CreativeTabs.tabTools);
        GameRegistry.registerItem(atlas, "magicAtlas");
        GameRegistry.registerItem(emptyAtlas, "emptyMagicAtlas");
        MinecraftForge.EVENT_BUS.register(new AtlasRetention());
    }

    public static void postInit() {
        if (atlas == null) return;
        Loaded.registerAspects();
        Loaded.registerResearch();
    }

    private static final class Loaded {
        static void registerAspects() {
            ThaumcraftApi.registerObjectTag(new ItemStack(AntiqueAtlasMod.itemEmptyAtlas),
                    new AspectList().add(Aspect.MIND, 2).add(Aspect.TRAVEL, 1));
            ThaumcraftApi.registerObjectTag(new ItemStack(AntiqueAtlasMod.itemAtlas, 1, OreDictionary.WILDCARD_VALUE),
                    new AspectList().add(Aspect.MIND, 3).add(Aspect.TRAVEL, 2).add(Aspect.SENSES, 1));
            ThaumcraftApi.registerObjectTag(new ItemStack(emptyAtlas),
                    new AspectList().add(Aspect.MIND, 2).add(Aspect.TRAVEL, 1)
                            .add(Aspect.MAGIC, 3).add(Aspect.TRAP, 1));
            ThaumcraftApi.registerObjectTag(new ItemStack(atlas, 1, OreDictionary.WILDCARD_VALUE),
                    new AspectList().add(Aspect.MIND, 3).add(Aspect.TRAVEL, 2).add(Aspect.SENSES, 1)
                            .add(Aspect.MAGIC, 3).add(Aspect.TRAP, 1));
            ThaumcraftApi.registerObjectTag(new ItemStack(AntiqueAtlasMod.blockSignpost, 1, OreDictionary.WILDCARD_VALUE),
                    new AspectList().add(Aspect.TREE, 3).add(Aspect.TRAVEL, 1).add(Aspect.SENSES, 1));
            ThaumcraftApi.registerObjectTag(new ItemStack(AntiqueAtlasMod.itemSignpostMarker),
                    new AspectList().add(Aspect.TOOL, 1).add(Aspect.SENSES, 2).add(Aspect.TRAVEL, 1));
        }

        static void registerResearch() {
            String key = "ANTIQUEATLAS_MAGIC";
            ItemStack output = new ItemStack(emptyAtlas);
            ShapedArcaneRecipe recipe = ThaumcraftApi.addArcaneCraftingRecipe(key, output,
                    new AspectList().add(Aspect.ORDER, 15).add(Aspect.AIR, 10).add(Aspect.EARTH, 10),
                    " E ", "GAG", " L ", 'E', Items.ender_pearl, 'G', Items.gold_ingot,
                    'A', AntiqueAtlasMod.itemEmptyAtlas, 'L', Items.leather);
            ItemStack ordinaryAtlas = new ItemStack(AntiqueAtlasMod.itemAtlas, 1, OreDictionary.WILDCARD_VALUE);
            new ResearchItem(key, "ARTIFICE", new AspectList().add(Aspect.MAGIC, 3)
                    .add(Aspect.MOTION, 3).add(Aspect.ORDER, 3), 3, 0, 2, output)
                    .setLost().setItemTriggers(ordinaryAtlas)
                    .setPages(new ResearchPage("antiqueatlas.research.magicAtlas"), new ResearchPage(recipe))
                    .registerResearchItem();
        }
    }
}
