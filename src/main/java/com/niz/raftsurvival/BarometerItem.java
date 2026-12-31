package com.niz.raftsurvival;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;

/** Right click to read the weather to come. */
public class BarometerItem extends Item {
    public BarometerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server && server.getLevelData() instanceof ServerLevelData data) {
            String text = forecast(data.isRaining(), data.isThundering(), data.getClearWeatherTime(),
                    data.getRainTime(), data.getThunderTime());
            player.displayClientMessage(Component.literal(text), false);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** A storm needs rain and thunder together; each timer counts down to its next change. */
    static String forecast(boolean raining, boolean thundering, int clear, int rainTime, int thunderTime) {
        if (raining && thundering) return "Barometer: RIBUT sekarang!";
        int ticks;
        if (clear > 0) ticks = clear + Math.max(rainTime, thunderTime);
        else if (raining) ticks = thunderTime;
        else if (thundering) ticks = rainTime;
        else ticks = Math.max(rainTime, thunderTime);
        int minutes = Math.max(1, Math.round(ticks / 1200.0F));
        return "Barometer: " + (raining ? "hujan sekarang, " : "cuaca tenang, ")
                + "ribut dijangka lebih kurang " + minutes + " minit lagi";
    }
}
