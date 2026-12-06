package net.mcreator.cbcgc.command;

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.mcreator.cbcgc.config.CbcGcFlamethrowerConfig;
import net.mcreator.cbcgc.weapon.CbcGcFlameServerFlow;

public final class CbcGcFlamethrowerCommands {
    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        var config=Commands.literal("config").executes(c->status(c.getSource()))
                .then(Commands.literal("extendedPackets").then(Commands.argument("value",BoolArgumentType.bool())
                        .executes(c->set(c.getSource(),"extendedPackets",Boolean.toString(BoolArgumentType.getBool(c,"value"))))))
                .then(integer("aimPacketsPerSecond",20,80)).then(integer("flowSegments",2,16))
                .then(integer("damageIntervalTicks",1,20)).then(integer("armorDamage",0,1000))
                .then(integer("charContactTicks",1,200))
                .then(Commands.literal("charBlocks").then(Commands.argument("value",BoolArgumentType.bool())
                        .executes(c->set(c.getSource(),"charBlocks",Boolean.toString(BoolArgumentType.getBool(c,"value"))))))
                .then(Commands.literal("directDamage").then(Commands.argument("value",DoubleArgumentType.doubleArg(0,100))
                        .executes(c->set(c.getSource(),"directDamage",Double.toString(DoubleArgumentType.getDouble(c,"value"))))));
        return Commands.literal("flamethrower").requires(s->s.hasPermission(2)).executes(c->status(c.getSource()))
                .then(config).then(Commands.literal("status").executes(c->status(c.getSource())));
    }
    private static LiteralArgumentBuilder<CommandSourceStack> integer(String key,int min,int max) {
        return Commands.literal(key).then(Commands.argument("value",IntegerArgumentType.integer(min,max))
                .executes(c->set(c.getSource(),key,Integer.toString(IntegerArgumentType.getInteger(c,"value")))));
    }
    private static int set(CommandSourceStack source,String key,String raw) {
        CbcGcFlamethrowerConfig.configure(key,raw,true);
        CbcGcFlameServerFlow.syncAll(source.getServer());
        source.sendSuccess(()->Component.literal("Огнемёт: "+key+" = "+raw+" (сохранено, применено)"),true);
        return 1;
    }
    private static int status(CommandSourceStack source) {
        source.sendSuccess(()->Component.literal("Огнемёт: extendedPackets="+CbcGcFlamethrowerConfig.extended()
                +", aimPacketsPerSecond="+CbcGcFlamethrowerConfig.rate()+", flowSegments="+CbcGcFlamethrowerConfig.segments()
                +", directDamage="+CbcGcFlamethrowerConfig.damage()+", damageIntervalTicks="+CbcGcFlamethrowerConfig.interval()
                +", armorDamage="+CbcGcFlamethrowerConfig.armorDamage()+", charBlocks="+CbcGcFlamethrowerConfig.charBlocks()
                +", charContactTicks="+CbcGcFlamethrowerConfig.charContactTicks()),false);
        return 1;
    }
    private CbcGcFlamethrowerCommands() { }
}
