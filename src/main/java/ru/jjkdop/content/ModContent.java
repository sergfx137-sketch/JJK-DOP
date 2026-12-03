package ru.jjkdop.content;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.jjkdop.JjkDop;

public final class ModContent {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, JjkDop.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, JjkDop.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, JjkDop.ID);

    /** Неразрушимая стена чёрного куба. */
    public static final RegistryObject<Block> VOID_WALL = BLOCKS.register("void_wall", () -> new Block(
            BlockBehaviour.Properties.of()
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .lightLevel(state -> 9)
                    .pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((state, level, pos, type) -> false)));

    public static final RegistryObject<EntityType<CubeKeeper>> CUBE_KEEPER = ENTITIES.register("cube_keeper",
            () -> EntityType.Builder.of(CubeKeeper::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .build("cube_keeper"));

    public static final RegistryObject<Item> PRISON_CUBE = ITEMS.register("prison_cube",
            () -> new CubeItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> TECHNIQUE_BOOK = ITEMS.register("technique_book",
            () -> new TechniqueBookItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> KEEPER_EGG = ITEMS.register("cube_keeper_spawn_egg",
            () -> new ForgeSpawnEggItem(CUBE_KEEPER, 0x1b1b24, 0x8a5cd1, new Item.Properties()));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(CUBE_KEEPER.get(), CubeKeeper.attributes().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(TECHNIQUE_BOOK);
                e.accept(KEEPER_EGG);
            }
        });
    }
}
