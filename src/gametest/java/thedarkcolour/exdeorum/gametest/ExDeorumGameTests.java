package thedarkcolour.exdeorum.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.DeferredRegister;
import thedarkcolour.exdeorum.block.BaitType;
import thedarkcolour.exdeorum.blockentity.AbstractCrucibleBlockEntity;
import thedarkcolour.exdeorum.blockentity.AbstractSieveBlockEntity;
import thedarkcolour.exdeorum.blockentity.BarrelBlockEntity;
import thedarkcolour.exdeorum.blockentity.InfestedLeavesBlockEntity;
import thedarkcolour.exdeorum.blockentity.MechanicalHammerBlockEntity;
import thedarkcolour.exdeorum.blockentity.MechanicalSieveBlockEntity;
import thedarkcolour.exdeorum.material.DefaultMaterials;
import thedarkcolour.exdeorum.registry.EBlocks;
import thedarkcolour.exdeorum.registry.EFluids;
import thedarkcolour.exdeorum.registry.EItems;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Run with {@code ./gradlew runGameTestServer}. */
@Mod(ExDeorumGameTests.ID)
public class ExDeorumGameTests {
    public static final String ID = "exdeorum_gametest";
    private static final String PLAYER_TEST = "bait_waits_for_player_to_leave";

    // Center of the 7x5x7 test area, with one layer of room below
    private static final BlockPos POS = new BlockPos(3, 1, 3);

    private final DeferredRegister<Consumer<GameTestHelper>> functions = DeferredRegister.create(Registries.TEST_FUNCTION, ID);
    private final Map<String, Integer> maxTicks = new LinkedHashMap<>();

    public ExDeorumGameTests(IEventBus modBus) {
        addBarrelTests();
        addCrucibleTests();
        addSieveTests();
        addToolTests();
        addMachineTests();
        addBaitTests();

        this.functions.register(modBus);
        modBus.addListener(this::registerTests);
    }

    private void add(String name, int ticks, Consumer<GameTestHelper> test) {
        this.functions.register(name, () -> test);
        this.maxTicks.put(name, ticks);
    }

    private void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("default"));
        // Has a real player in the level, so it must not run at the same time as the other tests
        var playerEnvironment = event.registerEnvironment(id("player"));

        this.maxTicks.forEach((name, ticks) -> event.registerTest(id(name), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                new TestData<>(name.equals(PLAYER_TEST) ? playerEnvironment : environment, id("empty"), ticks, 0, true, Rotation.NONE, false, 1, 1, false, 8)
        )));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    // region Barrels

    private void addBarrelTests() {
        add("barrel_composts_into_dirt", 400, helper -> {
            var barrel = place(helper, DefaultMaterials.OAK_BARREL.getBlock(), BarrelBlockEntity.class);
            var player = player(helper, new ItemStack(Items.APPLE, 12));

            for (int i = 0; i < 9; i++) {
                helper.useBlock(POS, player);
            }
            helper.assertValueEqual((int) barrel.compost, 900, "compost after 9 apples");
            helper.assertFalse(barrel.isComposting(), "barrel must not compost before it is full");
            helper.useBlock(POS, player);
            helper.assertTrue(barrel.isComposting(), "barrel should compost when full");
            helper.useBlock(POS, player);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "apples left (a full barrel takes no more)");

            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(barrel.getItem().is(Items.DIRT), "barrel should contain dirt"))
                    .thenExecute(() -> {
                        helper.useBlock(POS, player(helper, ItemStack.EMPTY));
                        helper.assertTrue(barrel.getItem().isEmpty(), "dirt should be taken out");
                        helper.assertItemEntityPresent(Items.DIRT);
                        helper.assertValueEqual((int) barrel.compost, 0, "compost after finishing");
                    })
                    .thenSucceed();
        });

        addMixing("clay", () -> Fluids.WATER, EItems.DUST, Items.CLAY);
        addMixing("ice", () -> Fluids.WATER, () -> Items.SNOWBALL, Items.ICE);
        addMixing("end_stone", () -> Fluids.LAVA, () -> Items.GLOWSTONE_DUST, Items.END_STONE);
        addMixing("magma_cream", () -> Fluids.LAVA, () -> Items.SLIME_BALL, Items.MAGMA_CREAM);
        addMixing("soul_soil", () -> Fluids.LAVA, () -> Items.SOUL_SAND, Items.SOUL_SOIL);
        addMixing("soul_sand", () -> EFluids.WITCH_WATER.get(), () -> Items.SAND, Items.SOUL_SAND);

        add("barrel_needs_full_fluid_to_mix", 20, helper -> {
            var barrel = place(helper, DefaultMaterials.STONE_BARREL.getBlock(), BarrelBlockEntity.class);
            fill(helper, barrel, Fluids.WATER, 999);
            var player = player(helper, new ItemStack(EItems.DUST.get()));
            helper.useBlock(POS, player);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "dust left");
            helper.assertValueEqual(barrel.getTank().getFluidAmount(), 999, "water left");
            helper.succeed();
        });

        add("barrel_milk_bucket_makes_slime_and_returns_bucket", 20, helper -> {
            var barrel = place(helper, DefaultMaterials.OAK_BARREL.getBlock(), BarrelBlockEntity.class);
            fill(helper, barrel, Fluids.WATER, 1000);
            var player = player(helper, new ItemStack(Items.MILK_BUCKET));
            helper.useBlock(POS, player);
            helper.assertTrue(barrel.getItem().is(Items.SLIME_BLOCK), "barrel should contain a slime block, has " + barrel.getItem());
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "player should get the bucket back, has " + player.getMainHandItem());
            helper.assertTrue(barrel.getTank().isEmpty(), "water should be used up");
            helper.succeed();
        });

        add("barrel_bucket_fill_and_drain", 20, helper -> {
            var barrel = place(helper, DefaultMaterials.OAK_BARREL.getBlock(), BarrelBlockEntity.class);
            var player = player(helper, new ItemStack(Items.WATER_BUCKET));
            helper.useBlock(POS, player);
            helper.assertTrue(barrel.hasFullWater(), "barrel should be full of water");
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "bucket should be emptied");
            helper.useBlock(POS, player);
            helper.assertTrue(barrel.getTank().isEmpty(), "barrel should be empty");
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "bucket should be filled");
            helper.succeed();
        });

        addFluidMixing("obsidian", () -> Fluids.LAVA, () -> Blocks.WATER, Items.OBSIDIAN);
        addFluidMixing("stone", () -> Fluids.WATER, () -> Blocks.LAVA, Items.STONE);
        addFluidMixing("netherrack", () -> EFluids.WITCH_WATER.get(), () -> Blocks.LAVA, Items.NETHERRACK);
        addFluidMixing("blackstone", () -> Fluids.LAVA, EBlocks.WITCH_WATER, Items.BLACKSTONE);

        add("barrel_mycelium_makes_witch_water", 400, helper -> {
            floor(helper, Blocks.MYCELIUM);
            var barrel = place(helper, DefaultMaterials.OAK_BARREL.getBlock(), BarrelBlockEntity.class);
            fill(helper, barrel, Fluids.WATER, 1000);
            helper.succeedWhen(() -> {
                helper.assertTrue(barrel.getTank().getFluid().getFluid() == EFluids.WITCH_WATER.get(), "barrel should contain witch water");
                helper.assertValueEqual(barrel.getTank().getFluidAmount(), 1000, "witch water amount");
            });
        });

        add("barrel_keeps_transform_progress_when_neighbor_changes", 60, helper -> {
            floor(helper, Blocks.MYCELIUM);
            var barrel = place(helper, DefaultMaterials.OAK_BARREL.getBlock(), BarrelBlockEntity.class);
            fill(helper, barrel, Fluids.WATER, 1000);
            helper.runAfterDelay(40, () -> {
                float progress = barrel.progress;
                helper.assertTrue(progress > 0, "transformation should have started");
                helper.setBlock(POS.east(), Blocks.GLASS);
                helper.assertValueEqual(barrel.progress, progress, "progress after a neighbor changed");
                helper.setBlock(POS.below(), Blocks.DIRT);
                helper.assertValueEqual(barrel.progress, 0f, "progress after the catalyst was removed");
                helper.succeed();
            });
        });

        add("barrel_keeps_progress_when_reloaded", 100, helper -> {
            floor(helper, Blocks.MYCELIUM);
            var barrel = place(helper, DefaultMaterials.OAK_BARREL.getBlock(), BarrelBlockEntity.class);
            fill(helper, barrel, Fluids.WATER, 1000);
            helper.runAfterDelay(40, () -> {
                float progress = barrel.progress;
                helper.assertTrue(progress > 0, "transformation should have started");
                helper.getLevel().removeBlockEntity(barrel.getBlockPos());
                helper.getLevel().setBlockEntity(reload(helper, barrel));
                helper.runAfterDelay(10, () -> {
                    float reloaded = helper.getBlockEntity(POS, BarrelBlockEntity.class).progress;
                    helper.assertTrue(reloaded > progress, "progress should continue from " + progress + ", is " + reloaded);
                    helper.succeed();
                });
            });
        });

        add("barrel_wood_burns_with_lava", 400, helper -> {
            fill(helper, place(helper, DefaultMaterials.OAK_BARREL.getBlock(), BarrelBlockEntity.class), Fluids.LAVA, 1000);
            helper.succeedWhenBlockPresent(Blocks.LAVA, POS);
        });

        add("barrel_stone_holds_lava", 400, helper -> {
            var barrel = place(helper, DefaultMaterials.STONE_BARREL.getBlock(), BarrelBlockEntity.class);
            fill(helper, barrel, Fluids.LAVA, 1000);
            helper.runAfterDelay(350, () -> {
                helper.assertBlockPresent(DefaultMaterials.STONE_BARREL.getBlock(), POS);
                helper.assertValueEqual(barrel.getTank().getFluidAmount(), 1000, "lava amount");
                helper.succeed();
            });
        });

        add("barrel_keeps_contents_when_reloaded", 20, helper -> {
            var barrel = place(helper, DefaultMaterials.OAK_BARREL.getBlock(), BarrelBlockEntity.class);
            var player = player(helper, new ItemStack(Items.APPLE, 3));
            for (int i = 0; i < 3; i++) {
                helper.useBlock(POS, player);
            }
            helper.assertValueEqual((int) reload(helper, barrel).compost, 300, "compost after reload");

            helper.setBlock(POS, Blocks.AIR);
            barrel = place(helper, DefaultMaterials.OAK_BARREL.getBlock(), BarrelBlockEntity.class);
            fill(helper, barrel, Fluids.WATER, 700);
            helper.assertValueEqual(reload(helper, barrel).getTank().getFluidAmount(), 700, "water after reload");
            helper.succeed();
        });
    }

    private void addMixing(String name, Supplier<Fluid> fluid, Supplier<? extends Item> input, Item result) {
        add("barrel_mixing_" + name, 20, helper -> {
            var barrel = place(helper, DefaultMaterials.STONE_BARREL.getBlock(), BarrelBlockEntity.class);
            fill(helper, barrel, fluid.get(), 1000);
            var player = player(helper, new ItemStack(input.get(), 2));
            helper.useBlock(POS, player);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "ingredients left");
            helper.assertTrue(barrel.getTank().isEmpty(), "fluid should be used up");
            helper.assertValueEqual(count(helper, result), 1, "result items");
            helper.succeed();
        });
    }

    private void addFluidMixing(String name, Supplier<Fluid> base, Supplier<? extends Block> above, Item result) {
        add("barrel_fluid_mixing_" + name, 60, helper -> {
            walls(helper);
            var barrel = place(helper, DefaultMaterials.STONE_BARREL.getBlock(), BarrelBlockEntity.class);
            fill(helper, barrel, base.get(), 1000);
            helper.setBlock(POS.above(), above.get());
            helper.succeedWhen(() -> {
                helper.assertTrue(barrel.getItem().is(result), "barrel should contain " + result + ", has " + barrel.getItem());
                helper.assertTrue(barrel.getTank().isEmpty(), "base fluid should be used up");
            });
        });
    }

    // endregion
    // region Crucibles

    private void addCrucibleTests() {
        add("lava_crucible_melts_cobblestone", 500, helper -> {
            // Heat value 2, and needs no supporting block
            helper.setBlock(POS.below(), Blocks.SOUL_LANTERN);
            var crucible = place(helper, DefaultMaterials.PORCELAIN_CRUCIBLE.getBlock(), AbstractCrucibleBlockEntity.class);
            var player = player(helper, new ItemStack(Items.COBBLESTONE, 5));
            for (int i = 0; i < 5; i++) {
                helper.useBlock(POS, player);
            }
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "cobblestone left (only 4 fit)");
            helper.assertValueEqual(crucible.getSolids(), 1000, "solids");
            helper.runAfterDelay(400, () -> {
                int lava = crucible.getTank().getFluidAmount();
                // 2 mB every half second
                helper.assertTrue(Math.abs(lava - 80) <= 2, "expected about 80 mB after 400 ticks, has " + lava);
                helper.assertValueEqual(lava + crucible.getSolids(), 1000, "lava + solids");
                helper.assertTrue(crucible.getTank().getFluid().getFluid() == Fluids.LAVA, "should contain lava");
                helper.succeed();
            });
        });

        add("lava_crucible_needs_heat", 120, helper -> {
            var crucible = place(helper, DefaultMaterials.PORCELAIN_CRUCIBLE.getBlock(), AbstractCrucibleBlockEntity.class);
            helper.useBlock(POS, player(helper, new ItemStack(Items.COBBLESTONE)));
            helper.runAfterDelay(100, () -> {
                helper.assertTrue(crucible.getTank().isEmpty(), "nothing should melt without heat");
                helper.assertValueEqual(crucible.getSolids(), 250, "solids");
                helper.succeed();
            });
        });

        add("water_crucible_melts_apples_into_water", 400, helper -> {
            var crucible = place(helper, DefaultMaterials.OAK_CRUCIBLE.getBlock(), AbstractCrucibleBlockEntity.class);
            helper.useBlock(POS, player(helper, new ItemStack(Items.APPLE)));
            helper.succeedWhen(() -> {
                helper.assertValueEqual(crucible.getTank().getFluidAmount(), 100, "water amount");
                helper.assertTrue(crucible.getTank().getFluid().getFluid() == Fluids.WATER, "should contain water");
                helper.assertValueEqual(reload(helper, crucible).getTank().getFluidAmount(), 100, "water after reload");
            });
        });

        add("crucible_rejects_other_items", 20, helper -> {
            var crucible = place(helper, DefaultMaterials.PORCELAIN_CRUCIBLE.getBlock(), AbstractCrucibleBlockEntity.class);
            var player = player(helper, new ItemStack(Items.APPLE));
            helper.useBlock(POS, player);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "apples left");
            helper.assertValueEqual(crucible.getSolids(), 0, "solids");
            helper.succeed();
        });
    }

    // endregion
    // region Sieves

    private void addSieveTests() {
        add("sieve_sifts_dirt_into_pebbles", 800, helper -> {
            walls(helper);
            var sieve = place(helper, DefaultMaterials.OAK_SIEVE.getBlock(), AbstractSieveBlockEntity.class);
            var player = player(helper, new ItemStack(EItems.STRING_MESH.get()));
            helper.useBlock(POS, player);
            helper.assertTrue(player.getMainHandItem().isEmpty(), "mesh should leave the hand");
            helper.assertTrue(sieve.getLogic().getMesh().is(EItems.STRING_MESH.get()), "mesh should be in the sieve");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 20));
            // One click inserts the dirt, ten clicks sift it
            helper.onEachTick(() -> {
                if (!player.getMainHandItem().isEmpty() || !sieve.getLogic().getContents().isEmpty()) {
                    helper.useBlock(POS, player);
                }
            });
            helper.succeedWhen(() -> {
                helper.assertTrue(player.getMainHandItem().isEmpty() && sieve.getLogic().getContents().isEmpty(), "all dirt should be sifted");
                // 20 rolls of 7 pebbles at 60%: 84 on average
                int pebbles = count(helper, EItems.STONE_PEBBLE.get());
                helper.assertTrue(pebbles > 50 && pebbles < 120, "expected about 84 stone pebbles, got " + pebbles);
            });
        });

        add("sieve_rejects_items_without_drops", 20, helper -> {
            var sieve = place(helper, DefaultMaterials.OAK_SIEVE.getBlock(), AbstractSieveBlockEntity.class);
            helper.useBlock(POS, player(helper, new ItemStack(EItems.STRING_MESH.get())));
            var player = player(helper, new ItemStack(Items.DIAMOND_BLOCK));
            helper.useBlock(POS, player);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "diamond blocks left");
            helper.assertTrue(sieve.getLogic().getContents().isEmpty(), "sieve should be empty");
            helper.succeed();
        });

        add("sieve_fills_connected_sieves", 20, helper -> {
            var otherPos = POS.east();
            helper.setBlock(otherPos, DefaultMaterials.OAK_SIEVE.getBlock());
            var other = helper.getBlockEntity(otherPos, AbstractSieveBlockEntity.class);
            var sieve = place(helper, DefaultMaterials.OAK_SIEVE.getBlock(), AbstractSieveBlockEntity.class);
            var player = player(helper, new ItemStack(EItems.STRING_MESH.get(), 2));
            helper.useBlock(POS, player);
            helper.useBlock(otherPos, player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 5));
            helper.useBlock(POS, player);
            helper.assertTrue(sieve.getLogic().getContents().is(Items.DIRT), "clicked sieve should be filled");
            helper.assertTrue(other.getLogic().getContents().is(Items.DIRT), "connected sieve should be filled");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 3, "dirt left");
            helper.succeed();
        });

        add("sieve_keeps_mesh_when_reloaded_and_drops_it_when_broken", 20, helper -> {
            var sieve = place(helper, DefaultMaterials.OAK_SIEVE.getBlock(), AbstractSieveBlockEntity.class);
            helper.useBlock(POS, player(helper, new ItemStack(EItems.IRON_MESH.get())));
            helper.assertTrue(reload(helper, sieve).getLogic().getMesh().is(EItems.IRON_MESH.get()), "mesh after reload");
            helper.destroyBlock(POS);
            helper.assertValueEqual(count(helper, EItems.IRON_MESH.get()), 1, "dropped meshes");
            helper.succeed();
        });
    }

    // endregion
    // region Tools

    private void addToolTests() {
        add("hammer_crushes_blocks", 20, helper -> {
            assertHammer(helper, Blocks.COBBLESTONE, Items.GRAVEL);
            assertHammer(helper, Blocks.GRAVEL, Items.SAND);
            assertHammer(helper, Blocks.SAND, EItems.DUST.get());
            assertHammer(helper, Blocks.NETHERRACK, EItems.CRUSHED_NETHERRACK.get());
            assertHammer(helper, Blocks.END_STONE, EItems.CRUSHED_END_STONE.get());
            assertHammer(helper, Blocks.DEEPSLATE, EItems.CRUSHED_DEEPSLATE.get());
            assertHammer(helper, Blocks.BLACKSTONE, EItems.CRUSHED_BLACKSTONE.get());
            helper.succeed();
        });

        add("crook_drops_silkworms_from_leaves", 20, helper -> {
            int withCrook = 0;
            int withoutCrook = 0;
            for (int i = 0; i < 4000; i++) {
                withCrook += drops(helper, Blocks.OAK_LEAVES.defaultBlockState(), EItems.CROOK.get()).getOrDefault(EItems.SILKWORM.get(), 0);
                withoutCrook += drops(helper, Blocks.OAK_LEAVES.defaultBlockState(), Items.STICK).getOrDefault(EItems.SILKWORM.get(), 0);
            }
            // 1% chance: 40 on average
            helper.assertTrue(withCrook > 10 && withCrook < 90, "expected about 40 silkworms, got " + withCrook);
            helper.assertValueEqual(withoutCrook, 0, "silkworms without a crook");
            helper.succeed();
        });

        add("silkworm_infests_leaves", 20, helper -> {
            helper.setBlock(POS, Blocks.BIRCH_LEAVES);
            var player = player(helper, new ItemStack(EItems.SILKWORM.get(), 2));
            helper.useBlock(POS, player);
            helper.assertBlockPresent(EBlocks.INFESTED_LEAVES.get(), POS);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "silkworms left");
            var leaves = helper.getBlockEntity(POS, InfestedLeavesBlockEntity.class);
            helper.assertTrue(leaves.getMimic().is(Blocks.BIRCH_LEAVES), "should look like birch leaves");
            helper.assertTrue(reload(helper, leaves).getMimic().is(Blocks.BIRCH_LEAVES), "should look like birch leaves after reload");
            helper.succeed();
        });

        add("grass_seeds_turn_dirt_into_grass", 20, helper -> {
            helper.setBlock(POS, Blocks.DIRT);
            helper.useBlock(POS, player(helper, new ItemStack(EItems.GRASS_SEEDS.get())));
            helper.assertBlockPresent(Blocks.GRASS_BLOCK, POS);
            helper.succeed();
        });
    }

    private static void assertHammer(GameTestHelper helper, Block block, Item expected) {
        helper.assertValueEqual(drops(helper, block.defaultBlockState(), EItems.DIAMOND_HAMMER.get()), Map.of(expected, 1), "drops of " + block);
    }

    private static Map<Item, Integer> drops(GameTestHelper helper, BlockState state, Item tool) {
        var result = new HashMap<Item, Integer>();
        for (var stack : Block.getDrops(state, helper.getLevel(), helper.absolutePos(POS), null, null, new ItemStack(tool))) {
            result.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return result;
    }

    // endregion
    // region Machines

    private void addMachineTests() {
        add("mechanical_hammer_crushes_with_energy", 300, helper -> {
            var hammer = place(helper, EBlocks.MECHANICAL_HAMMER.get(), MechanicalHammerBlockEntity.class);
            int energy = hammer.getEnergyStorage().receiveEnergy(40_000, false);
            insert(helper, hammer.getItemHandler(), new ItemStack(Items.COBBLESTONE));
            helper.succeedWhen(() -> {
                helper.assertValueEqual(count(hammer.getItemHandler(), Items.GRAVEL), 1, "gravel");
                helper.assertValueEqual(count(hammer.getItemHandler(), Items.COBBLESTONE), 0, "cobblestone left");
                helper.assertTrue(hammer.getEnergyStorage().getEnergyStored() < energy, "energy should be used");
            });
        });

        add("mechanical_sieve_sifts_with_energy", 700, helper -> {
            var sieve = place(helper, EBlocks.MECHANICAL_SIEVE.get(), MechanicalSieveBlockEntity.class);
            sieve.getEnergyStorage().receiveEnergy(40_000, false);
            insert(helper, sieve.getItemHandler(), new ItemStack(EItems.STRING_MESH.get()));
            insert(helper, sieve.getItemHandler(), new ItemStack(Items.DIRT, 5));
            helper.succeedWhen(() -> {
                helper.assertValueEqual(count(sieve.getItemHandler(), Items.DIRT), 0, "dirt left");
                helper.assertTrue(sieve.getLogic().getContents().isEmpty(), "sieve should be done");
                helper.assertTrue(count(sieve.getItemHandler(), EItems.STONE_PEBBLE.get()) > 0, "should output stone pebbles");
            });
        });

        add("mechanical_hammer_needs_energy", 260, helper -> {
            var hammer = place(helper, EBlocks.MECHANICAL_HAMMER.get(), MechanicalHammerBlockEntity.class);
            insert(helper, hammer.getItemHandler(), new ItemStack(Items.COBBLESTONE));
            helper.runAfterDelay(240, () -> {
                helper.assertValueEqual(count(hammer.getItemHandler(), Items.COBBLESTONE), 1, "cobblestone left");
                helper.succeed();
            });
        });
    }

    private static void insert(GameTestHelper helper, IItemHandler handler, ItemStack stack) {
        for (int i = 0; i < handler.getSlots() && !stack.isEmpty(); i++) {
            stack = handler.insertItem(i, stack, false);
        }
        helper.assertTrue(stack.isEmpty(), "machine should accept the item, left: " + stack);
    }

    private static int count(IItemHandler handler, Item item) {
        int count = 0;
        for (int i = 0; i < handler.getSlots(); i++) {
            if (handler.getStackInSlot(i).is(item)) {
                count += handler.getStackInSlot(i).getCount();
            }
        }
        return count;
    }

    // endregion
    // region Baits

    private void addBaitTests() {
        for (var type : BaitType.values()) {
            // A 10% chance per second, so the timeout is long enough to not fail by bad luck
            add("bait_attracts_" + type.getSerializedName(), 4000, helper -> {
                var entity = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(type.getSerializedName()));
                placeBait(helper, type);
                helper.succeedWhen(() -> {
                    helper.assertBlockNotPresent(EBlocks.BAITS.get(type).get(), POS);
                    helper.assertEntityPresent(entity);
                });
            });
        }

        add("bait_ignores_wrong_ground", 2000, helper -> {
            floor(helper, Blocks.STONE);
            helper.setBlock(POS, EBlocks.BAITS.get(BaitType.COW).get());
            assertBaitStays(helper, BaitType.COW, EntityType.COW);
        });

        add("bait_fish_needs_water", 2000, helper -> {
            floor(helper, Blocks.STONE);
            helper.setBlock(POS, EBlocks.BAITS.get(BaitType.COD).get());
            assertBaitStays(helper, BaitType.COD, EntityType.COD);
        });

        add(PLAYER_TEST, 6000, helper -> {
            @SuppressWarnings("removal")
            var player = helper.makeMockServerPlayerInLevel();
            var center = helper.absolutePos(POS).getCenter();
            player.snapTo(center.x + 2, center.y, center.z);
            placeBait(helper, BaitType.COW);
            helper.runAfterDelay(1900, () -> {
                // Remove the player first, so it never leaks into other tests
                helper.getLevel().getServer().getPlayerList().remove(player);
                helper.assertBlockPresent(EBlocks.BAITS.get(BaitType.COW).get(), POS);
                helper.assertEntityNotPresent(EntityType.COW);
                helper.succeedWhen(() -> helper.assertEntityPresent(EntityType.COW));
            });
        });
    }

    private static void placeBait(GameTestHelper helper, BaitType type) {
        boolean water = switch (type) {
            case AXOLOTL, SQUID, GLOW_SQUID, COD, SALMON, TROPICAL_FISH -> true;
            default -> false;
        };
        floor(helper, switch (type) {
            case MOOSHROOM -> Blocks.MYCELIUM;
            case TURTLE -> Blocks.SAND;
            default -> water ? Blocks.STONE : Blocks.GRASS_BLOCK;
        });
        walls(helper);
        helper.setBlock(POS, EBlocks.BAITS.get(type).get().defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, water));
    }

    private static void assertBaitStays(GameTestHelper helper, BaitType type, EntityType<?> entity) {
        // 95 checks: a bait that ignores its requirements survives this with a chance of 0.005%
        helper.runAfterDelay(1900, () -> {
            helper.assertBlockPresent(EBlocks.BAITS.get(type).get(), POS);
            helper.assertEntityNotPresent(entity);
            helper.succeed();
        });
    }

    // endregion
    // region Helpers

    private static <T extends BlockEntity> T place(GameTestHelper helper, Block block, Class<T> type) {
        helper.setBlock(POS, block);
        return helper.getBlockEntity(POS, type);
    }

    private static void floor(GameTestHelper helper, Block block) {
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                helper.setBlock(x, 0, z, block);
            }
        }
    }

    /** Keeps mobs, items and fluids inside the test area */
    private static void walls(GameTestHelper helper) {
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                if (x == 0 || z == 0 || x == 6 || z == 6) {
                    for (int y = 1; y < 5; y++) {
                        helper.setBlock(x, y, z, Blocks.GLASS);
                    }
                }
            }
        }
    }

    private static Player player(GameTestHelper helper, ItemStack held) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player;
    }

    private static void fill(GameTestHelper helper, BarrelBlockEntity barrel, Fluid fluid, int amount) {
        helper.assertValueEqual(barrel.getTank().fill(new FluidStack(fluid, amount), FluidAction.EXECUTE), amount, "filled amount");
    }

    private static int count(GameTestHelper helper, Item item) {
        return helper.getEntities(EntityType.ITEM).stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Saves the block entity and loads the result into a new one */
    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> T reload(GameTestHelper helper, T blockEntity) {
        var registries = helper.getLevel().registryAccess();
        return (T) BlockEntity.loadStatic(blockEntity.getBlockPos(), blockEntity.getBlockState(), blockEntity.saveWithFullMetadata(registries), registries);
    }

    // endregion
}
