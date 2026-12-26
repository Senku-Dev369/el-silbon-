package silbon;

import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class Content {
    public static Block CROP, STRING_BLOCK;
    public static Item CHILI, SEEDS, STRING, BONE;

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("silbon", path);
    }

    static class ChiliCrop extends CropBlock {
        ChiliCrop(BlockBehaviour.Properties p) { super(p); }
        @Override
        protected ItemLike getBaseSeedId() { return SEEDS; }
    }

    static class ChiliItem extends Item {
        ChiliItem(Item.Properties p) { super(p); }
        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (!level.isClientSide()) user.igniteForSeconds(4);
            return super.finishUsingItem(stack, level, user);
        }
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> make, BlockBehaviour.Properties p) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, make.apply(p.setId(key)));
    }

    private static Item item(String name, Function<Item.Properties, Item> make, Item.Properties p) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, make.apply(p.setId(key)));
    }

    static void register() {
        CROP = block("chili_crop", ChiliCrop::new, BlockBehaviour.Properties.ofFullCopy(Blocks.WHEAT));
        STRING_BLOCK = block("chili_string", Block::new, BlockBehaviour.Properties.of().noCollision().instabreak().noOcclusion());
        CHILI = item("chili", ChiliItem::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3f).alwaysEdible().build()));
        SEEDS = item("chili_seeds", p -> new BlockItem(CROP, p), new Item.Properties());
        STRING = item("chili_string", p -> new BlockItem(STRING_BLOCK, p), new Item.Properties());
        BONE = item("small_bone", Item::new, new Item.Properties().stacksTo(1));
    }
}
