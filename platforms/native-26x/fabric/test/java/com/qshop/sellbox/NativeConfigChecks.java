package com.qshop.sellbox;


import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Java 25 native codec and domain fixtures. Real native transfers, menu clicks and wallet integration are tested separately. */
import static com.qshop.sellbox.NativeSellBoxChecks.*;

final class NativeConfigChecks {
    static void run(Path directory) throws Exception {
        Files.createDirectories(directory);
        Path path = directory.resolve("qshop_sellbox.json");
        Files.writeString(path, """
                {"defaultCurrency":"fixture","sellSound":false,"priceRules":[
                    "minecraft:oak_log|3", "invalid", "minecraft:stick|1.5|other"],
                 "nbtMultipliers":["minecraft:oak_log|{qa:1b}|2"],
                 "priceTooltipCurrencies":["fixture","other"]}
                """);
        SellBoxConfig.refresh(path);
        equal("fixture", SellBoxConfig.defaultCurrency());
        equal(false, SellBoxConfig.sellSoundEnabled());
        equal(3, SellBoxConfig.rules().size());
        equal("fixture", SellBoxConfig.rules().get(0).currency());
        equal("other", SellBoxConfig.rules().get(1).currency());
        equal(PriceRule.Kind.MULTIPLIER, SellBoxConfig.rules().get(2).kind());
        equal(List.of("fixture", "other"), SellBoxConfig.priceTooltipCurrencies());
        Files.writeString(path, "{");
        SellBoxConfig.refresh(path);
        equal("{", Files.readString(path));
        equal("fixture", SellBoxConfig.defaultCurrency());
        equal(3, SellBoxConfig.rules().size());
    }

}
