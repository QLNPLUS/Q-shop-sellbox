package com.qshop.sellbox.jade;

import com.qshop.sellbox.SellBoxBlock;
import com.qshop.sellbox.SellBoxBlockEntity;
import com.qshop.sellbox.SellMode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.theme.IThemeHelper;

/**
 * Jade 兼容：在出售箱的悬浮信息里显示工作状态。
 *
 * <p>显示内容：出售模式（间隔出售/关闭时出售）+ 下次出售倒计时。</p>
 * <p>用主题色标记状态：绿色=间隔出售（正常工作中），黄色=关闭时出售。</p>
 *
 * <p>服务端只负责把状态写进 {@link CompoundTag}，客户端只读不写，
 * 因此出售箱在纯服务端运行时不会触发任何 Jade 代码。</p>
 */
@WailaPlugin("qshop_sellbox")
public class SellBoxJadePlugin implements IWailaPlugin {

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new DataProvider(), SellBoxBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new ComponentProvider(), SellBoxBlock.class);
    }

    /** 把出售模式和工作状态写进发给客户端的数据包。 */
    private static class DataProvider implements IServerDataProvider<BlockAccessor> {
        private static final ResourceLocation UID =
                ResourceLocation.fromNamespaceAndPath("qshop_sellbox", "sell_mode");

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            BlockEntity blockEntity = accessor.getBlockEntity();
            if (blockEntity instanceof SellBoxBlockEntity box) {
                data.putInt("sellMode", box.sellMode().ordinal());
                data.putInt("saleIntervalTicks", box.saleIntervalTicks());
                data.putBoolean("powered", box.powered());

                // 计算剩余时间（tick）：尚未开始计时或刚刚触发时，回退成一个完整间隔，
                // 这样玩家总能看到倒计时，而不是一行空着的面板。
                long now = box.getGameTime();
                long nextSale = box.nextSaleTick();
                int remainingTicks;
                if (nextSale > now) {
                    remainingTicks = (int) (nextSale - now);
                } else {
                    remainingTicks = box.saleIntervalTicks();
                }
                data.putInt("remainingTicks", remainingTicks);
            }
        }
    }

    /** 显示出售模式、工作状态颜色和倒计时。 */
    private static class ComponentProvider implements IBlockComponentProvider {
        private static final ResourceLocation UID =
                ResourceLocation.fromNamespaceAndPath("qshop_sellbox", "sell_mode");

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("sellMode")) {
                return;
            }

            SellMode mode = SellMode.fromId(data.getInt("sellMode"));
            boolean powered = data.getBoolean("powered");
            IThemeHelper theme = IThemeHelper.get();
            Component modeText = Component.translatable(mode.translationKey());

            // 用颜色标记工作状态
            Component statusText;
            if (powered) {
                // 红石信号关停：红色
                statusText = Component.translatable("qshop_sellbox.jade.powered")
                        .withStyle(net.minecraft.ChatFormatting.RED);
            } else if (mode == SellMode.INTERVAL) {
                // 间隔出售：绿色（正常工作中）。Jade 15 的 theme.success 在 dark 主题下偏白，这里显式着色。
                statusText = modeText.copy().withStyle(net.minecraft.ChatFormatting.GREEN);
            } else {
                // 关闭时出售：黄色（Jade 的 theme.info 在 dark 主题下是白色，必须显式着色）
                statusText = modeText.copy().withStyle(net.minecraft.ChatFormatting.YELLOW);
            }

            tooltip.add(Component.translatable("qshop_sellbox.jade.working", statusText));

            // 显示倒计时（仅间隔出售模式）。
            // Jade 的 theme.seconds(int) 接收的是 tick 数、内部自己换算成秒，这里不能再除 20。
            int remainingTicks = data.getInt("remainingTicks");
            if (mode == SellMode.INTERVAL && remainingTicks > 0) {
                // Jade 15.x 的 seconds 需要 tick 数和每秒 tick 数（20）两个参数，内部自己换算成秒/分。
                tooltip.add(Component.translatable("qshop_sellbox.jade.countdown",
                        theme.seconds(remainingTicks, 20.0f)));
            }
        }
    }
}
