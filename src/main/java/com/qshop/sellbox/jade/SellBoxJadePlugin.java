package com.qshop.sellbox.jade;

import com.qshop.sellbox.SellBoxBlock;
import com.qshop.sellbox.SellBoxBlockEntity;
import com.qshop.sellbox.SellMode;
import com.qshop.sellbox.SellInterval;
import com.qshop.sellbox.SellIntervalText;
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
                data.putInt("remainingTicks", SellInterval.remainingTicks(box.saleIntervalTicks(), now, nextSale));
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
                // 红石信号关停：红色，提醒玩家这不是配置里的禁售，而是被充能挂起
                statusText = Component.translatable("qshop_sellbox.jade.powered")
                        .withStyle(net.minecraft.ChatFormatting.RED);
            } else if (mode == SellMode.INTERVAL) {
                // 间隔出售：绿色（正常工作中）
                statusText = theme.success(modeText);
            } else {
                // 关闭时出售：黄色（注意 Jade 的 theme.info 在 dark 主题下是白色，必须显式着色）
                statusText = modeText.copy().withStyle(net.minecraft.ChatFormatting.YELLOW);
            }

            tooltip.add(Component.translatable("qshop_sellbox.jade.working", statusText));

            if (mode == SellMode.INTERVAL) {
                int intervalTicks = data.getInt("saleIntervalTicks");
                if (intervalTicks >= SellInterval.MIN_TICKS) {
                    tooltip.add(Component.translatable("qshop_sellbox.jade.interval",
                            SellIntervalText.configuredDuration(intervalTicks)));
                }
                int remainingTicks = data.getInt("remainingTicks");
                // Show only the stable configured duration for sub-second intervals or while paused.
                if (SellIntervalText.showCountdown(intervalTicks, remainingTicks, powered)) {
                    tooltip.add(Component.translatable("qshop_sellbox.jade.countdown",
                            SellIntervalText.duration(remainingTicks)));
                }
            }
        }
    }
}
