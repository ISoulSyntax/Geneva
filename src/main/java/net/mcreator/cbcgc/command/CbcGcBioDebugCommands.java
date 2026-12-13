package net.mcreator.cbcgc.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.mcreator.cbcgc.bio.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Locale;
import java.time.Instant;

/** Explicit operator-only test entry point; no ordinary item use, syringe injection or spreading is added. */
public final class CbcGcBioDebugCommands {
    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("bio").requires(source -> source.hasPermission(2))
                .executes(context -> help(context.getSource()))
                .then(Commands.literal("infect").then(Commands.argument("target", EntityArgument.entity())
                        .executes(context -> infect(context.getSource(), EntityArgument.getEntity(context, "target")))))
                .then(Commands.literal("status").then(Commands.argument("target", EntityArgument.entity())
                        .executes(context -> status(context.getSource(), EntityArgument.getEntity(context, "target")))))
                .then(Commands.literal("clear").then(Commands.argument("target", EntityArgument.entity())
                        .executes(context -> clear(context.getSource(), EntityArgument.getEntity(context, "target")))))
                .then(Commands.literal("elapse").then(Commands.argument("target", EntityArgument.entity())
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 168 * 60 * 60))
                                .executes(context -> elapse(context.getSource(), EntityArgument.getEntity(context, "target"),
                                        IntegerArgumentType.getInteger(context, "seconds"))))));
    }

    private static int help(CommandSourceStack source) {
        source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.help"), false);
        return 1;
    }
    private static int infect(CommandSourceStack source, Entity target) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (!(target instanceof LivingEntity living)) return invalid(source);
        var player = source.getPlayerOrException();
        var result = CbcGcInfections.assign(living, player.getMainHandItem(), System.currentTimeMillis());
        if (result != CbcGcInfections.Assignment.ADDED) {
            source.sendFailure(Component.translatable("command.cbc_gc.bio.assign." + result.name().toLowerCase(Locale.ROOT)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.assigned", target.getDisplayName()), true);
        return 1;
    }
    private static int status(CommandSourceStack source, Entity target) {
        if (!(target instanceof LivingEntity living)) return invalid(source);
        long now = System.currentTimeMillis();
        var infections = CbcGcInfections.list(living, now);
        source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.report.title",target.getDisplayName())
                .withStyle(ChatFormatting.AQUA,ChatFormatting.BOLD),false);
        source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.report.count",infections.size())
                .withStyle(ChatFormatting.GRAY),false);
        if(infections.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.report.empty").withStyle(ChatFormatting.YELLOW),false);
            return 0;
        }
        for (var infection : infections) {
            var snapshot = infection.snapshot(now);
            source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.report.strain",infection.strainId().toString())
                    .withStyle(ChatFormatting.GOLD),false);
            heading(source,"command.cbc_gc.bio.report.category.fact");
            row(source,"command.cbc_gc.bio.report.first_infected",formatInstant(infection.firstInfectedAt()));
            row(source,"command.cbc_gc.bio.report.age",formatDuration(infection.ageMillis(now)));
            row(source,"command.cbc_gc.bio.report.deaths",infection.deathsWhileInfected());
            heading(source,"command.cbc_gc.bio.report.category.course");
            row(source,"command.cbc_gc.bio.report.phase",
                    Component.translatable(infection.recoveryMillis()>0?"debug.cbc_gc.progression.recovery":
                            "bio.cbc_gc.phase."+snapshot.phase().name().toLowerCase(Locale.ROOT)));
            row(source,"command.cbc_gc.bio.report.load",infection.molecularUnits());
            row(source,"command.cbc_gc.bio.report.clearance",String.format(Locale.ROOT,"%.1f",infection.clearance()*100));
            row(source,"command.cbc_gc.bio.report.active_remaining",infection.cleared()?formatDuration(infection.recoveryMillis())
                    :Component.translatable("command.cbc_gc.bio.report.no_expiry"));
            row(source,"command.cbc_gc.bio.report.incubation",formatDuration(infection.incubationMillis()));
            row(source,"command.cbc_gc.bio.report.latency",formatDuration(infection.latencyMillis()));
            row(source,"command.cbc_gc.bio.report.check",infection.onlineTicksUntilCheck());
            heading(source,"command.cbc_gc.bio.report.category.modules");
            var levels=infection.blueprint().levels();
            boolean any=false;
            for(var module:CbcGcPathogenModules.MVP) {
                int level=levels[CbcGcPathogenModules.indexOf(module.id())];
                if(level==0) continue;
                any=true;
                var category=Component.translatable("command.cbc_gc.bio.report.module_category."+
                        module.category().name().toLowerCase(Locale.ROOT));
                var name=Component.translatable(module.translationKey());
                row(source,"command.cbc_gc.bio.report.module",category,name,level);
            }
            if(!any) source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.report.no_modules").withStyle(ChatFormatting.GRAY),false);
            source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.report.notes",
                    CbcGcInfection.CHECK_INTERVAL_TICKS,CbcGcInfection.CHECK_INTERVAL_TICKS / (60 * 20))
                    .withStyle(ChatFormatting.DARK_GRAY),false);
        }
        return infections.size();
    }
    private static void heading(CommandSourceStack source,String key) {
        source.sendSuccess(() -> Component.translatable(key).withStyle(ChatFormatting.AQUA,ChatFormatting.BOLD),false);
    }
    private static void row(CommandSourceStack source,String key,Object... args) {
        source.sendSuccess(() -> Component.translatable(key,args).withStyle(ChatFormatting.WHITE),false);
    }
    private static String formatDuration(long millis) {
        long seconds=Math.max(0,millis/1000);
        long days=seconds/86400; seconds%=86400;
        long hours=seconds/3600; seconds%=3600;
        long minutes=seconds/60; seconds%=60;
        return days+"д "+hours+"ч "+minutes+"м "+seconds+"с";
    }
    private static String formatInstant(long millis) { return Instant.ofEpochMilli(millis).toString(); }
    private static int clear(CommandSourceStack source, Entity target) {
        if (!(target instanceof LivingEntity living)) return invalid(source);
        int removed = CbcGcInfections.clear(living, null, System.currentTimeMillis());
        source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.cleared", target.getDisplayName(), removed), true);
        return removed;
    }
    private static int invalid(CommandSourceStack source) {
        source.sendFailure(Component.translatable("command.cbc_gc.bio.living_required"));
        return 0;
    }
    private static int elapse(CommandSourceStack source, Entity target, int seconds) {
        if (!(target instanceof LivingEntity living)) return invalid(source);
        int changed = CbcGcInfections.debugElapse(living, seconds * 1000L, System.currentTimeMillis());
        source.sendSuccess(() -> Component.translatable("command.cbc_gc.bio.elapsed", target.getDisplayName(), seconds, changed), true);
        return changed;
    }
    private CbcGcBioDebugCommands() { }
}
