package com.obsidianhorizont.purpledepths;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.item.Item;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateManager;
import java.util.*;

public class PurpleDepths implements ModInitializer {
    public static final String MODID = "obsidianhorizont";
    public static final Item[] KEYS = new Item[5];
    public static final Map<UUID, Integer> LEVELS = new HashMap<>();
    private static final int[] REQUIRED = {1, 5, 10, 15, 20};
    private static final String[] BOSSES = {"§5Хранитель Осколков", "§5Пустотный Рыцарь", "§5Аметистовый Колосс", "§5Архонт Бездны", "§dСердце Фиолетовой Бездны"};
    private static final EntityType<?>[] BOSS_TYPES = {EntityType.ENDERMAN, EntityType.WITHER_SKELETON, EntityType.RAVAGER, EntityType.WITHER_SKELETON, EntityType.ENDER_DRAGON};
    private static final Map<UUID, ServerBossBar> BARS = new HashMap<>();

    @Override public void onInitialize() {
        for (int i=0;i<5;i++) {
            final int tier=i+1;
            KEYS[i]=Registry.register(Registries.ITEM, Identifier.of(MODID,"dungeon_key_t"+tier),
                new Item(new Item.Settings().maxCount(16)));
        }
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> {
            for (Item key: KEYS) entries.add(key);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.getWorld() instanceof ServerWorld world) || !(source.getAttacker() instanceof ServerPlayerEntity player)) return;
            if (entity instanceof EnderDragonEntity) addXp(player, 1000);
            else if (entity.getCustomName()!=null && entity.getCustomName().getString().contains("Босс")) addXp(player, 250);
            else addXp(player, 5);
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack=player.getStackInHand(hand);
            for (int i=0;i<5;i++) if (stack.isOf(KEYS[i]) && player instanceof ServerPlayerEntity sp && !world.isClient) {
                enter(sp,i+1); if (!sp.isCreative()) stack.decrement(1);
                return TypedActionResult.success(stack, false);
            }
            return TypedActionResult.pass(stack);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
            CommandManager.literal("oh")
              .then(CommandManager.literal("level").executes(ctx -> {
                  ServerPlayerEntity p=ctx.getSource().getPlayerOrThrow();
                  int lvl=level(p); ctx.getSource().sendFeedback(()->Text.literal("Dungeon Level: "+lvl+" | XP: "+xp(p)),false); return 1;
              }))
              .then(CommandManager.literal("setlevel").then(CommandManager.argument("player", net.minecraft.command.argument.EntityArgumentType.player())
                .then(CommandManager.argument("level",IntegerArgumentType.integer(1,1000)).requires(s->s.hasPermissionLevel(2)).executes(ctx->{
                    ServerPlayerEntity p=net.minecraft.command.argument.EntityArgumentType.getPlayer(ctx,"player");
                    set(p,IntegerArgumentType.getInteger(ctx,"level"),0); return 1;
                }))))
              .then(CommandManager.literal("reset").then(CommandManager.argument("player",net.minecraft.command.argument.EntityArgumentType.player()).requires(s->s.hasPermissionLevel(2)).executes(ctx->{
                  ServerPlayerEntity p=net.minecraft.command.argument.EntityArgumentType.getPlayer(ctx,"player"); set(p,1,0); return 1;
              })))
              .then(CommandManager.literal("enter").then(CommandManager.argument("tier",IntegerArgumentType.integer(1,5)).executes(ctx->{
                  enter(ctx.getSource().getPlayerOrThrow(),IntegerArgumentType.getInteger(ctx,"tier")); return 1;
              })))
              .then(CommandManager.literal("givekey").then(CommandManager.argument("tier",IntegerArgumentType.integer(1,5)).requires(s->s.hasPermissionLevel(2)).executes(ctx->{
                  ServerPlayerEntity p=ctx.getSource().getPlayerOrThrow(); p.giveItemStack(new ItemStack(KEYS[IntegerArgumentType.getInteger(ctx,"tier")-1])); return 1;
              })))
              .then(CommandManager.literal("hub").executes(ctx->{ hub(ctx.getSource().getPlayerOrThrow()); return 1; }))
        ));
    }
    private static int level(ServerPlayerEntity p){return LEVELS.getOrDefault(p.getUuid(),1);}
    private static int xp(ServerPlayerEntity p){return state(p.getServer()).xp.getOrDefault(p.getUuid(),0);}
    private static void set(ServerPlayerEntity p,int lvl,int value){LEVELS.put(p.getUuid(),lvl); State s=state(p.getServer()); s.xp.put(p.getUuid(),value); s.markDirty(); p.sendMessage(Text.literal("§5Dungeon Level: "+lvl),false);}
    private static State state(MinecraftServer server){return server.getOverworld().getPersistentStateManager().getOrCreate(State.TYPE,"obsidianhorizont_progress");}
    private static void addXp(ServerPlayerEntity p,int amount){
        State s=state(p.getServer()); int total=s.xp.getOrDefault(p.getUuid(),0)+amount;
        int lvl=level(p); while(lvl<100 && total>=lvl*100){total-=lvl*100;lvl++;p.sendMessage(Text.literal("§dDungeon Level повышен до "+lvl+"!"),false);}
        LEVELS.put(p.getUuid(),lvl); s.xp.put(p.getUuid(),total); s.markDirty();
    }
    private static void hub(ServerPlayerEntity p){
        ServerWorld w=p.getServer().getOverworld(); p.teleport(w,0.5,100,0.5,Set.of(),0,0);
        p.sendMessage(Text.literal("§5Purple Depths — Хаб. Используй /oh enter 1 или ключ тира I."),false);
    }
    private static void enter(ServerPlayerEntity p,int tier){
        if(level(p)<REQUIRED[tier-1]) {p.sendMessage(Text.literal("§cДля тира "+tier+" нужен Dungeon Level "+REQUIRED[tier-1]+"."),false);return;}
        ServerWorld w=p.getServer().getOverworld();
        int x= tier*400; p.teleport(w,x+0.5,90,0.5,Set.of(),0,0);
        // Build a compact, self-contained arena from vanilla blocks.
        BlockPos c=new BlockPos(x,89,0);
        for(int dx=-8;dx<=8;dx++) for(int dz=-8;dz<=8;dz++){
            w.setBlockState(c.add(dx,0,dz), (Math.abs(dx)==8||Math.abs(dz)==8)?net.minecraft.block.Blocks.OBSIDIAN.getDefaultState():net.minecraft.block.Blocks.AMETHYST_BLOCK.getDefaultState());
            for(int dy=1;dy<=5;dy++) w.setBlockState(c.add(dx,dy,dz),net.minecraft.block.Blocks.AIR.getDefaultState());
        }
        p.sendMessage(Text.literal("§5Тир "+tier+": "+BOSSES[tier-1]+" ждёт тебя в центре арены."),false);
        for(int n=0;n<3+tier;n++){
            HostileEntity mob=(HostileEntity)EntityType.ENDERMITE.create(w);
            if(mob!=null){mob.refreshPositionAndAngles(x+Math.random()*8-4,90,Math.random()*8-4,0,0);w.spawnEntity(mob);}
        }
        LivingEntity boss=(LivingEntity)BOSS_TYPES[tier-1].create(w);
        if(boss!=null){
            boss.refreshPositionAndAngles(x+0.5,90,5.5,0,0);
            boss.setCustomName(Text.literal(BOSSES[tier-1]+" — Босс"));
            boss.setCustomNameVisible(true);
            double hp=100+tier*100;
            boss.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(hp); boss.setHealth((float)hp);
            boss.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(8+tier*4);
            w.spawnEntity(boss);
            ServerBossBar bar=new ServerBossBar(Text.literal(BOSSES[tier-1]), BossBar.Color.PURPLE,BossBar.Style.PROGRESS);
            bar.addPlayer(p); BARS.put(boss.getUuid(),bar);
            boss.setGlowing(true);
        }
        w.spawnParticles(ParticleTypes.PORTAL,x,91,0,100,5,2,5,0.1);
        w.playSound(null,x,90,0,SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,net.minecraft.sound.SoundCategory.AMBIENT,1,0.7f);
    }
    public static class State extends PersistentState {
        final Map<UUID,Integer> xp=new HashMap<>();
        static final Type<State> TYPE=new Type<>(State::new,State::fromNbt,null);
        static State fromNbt(NbtCompound nbt, net.minecraft.registry.RegistryWrapper.WrapperLookup lookup){
            State s=new State(); NbtCompound data=nbt.getCompound("xp");
            for(String k:data.getKeys()) try{s.xp.put(UUID.fromString(k),data.getInt(k));}catch(Exception ignored){}
            return s;
        }
        @Override public NbtCompound writeNbt(NbtCompound nbt,net.minecraft.registry.RegistryWrapper.WrapperLookup lookup){
            NbtCompound data=new NbtCompound(); xp.forEach((k,v)->data.putInt(k.toString(),v)); nbt.put("xp",data); return nbt;
        }
    }
}
