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

        Files.writeString(path, """
                {"defaultCurrency":"fixture","markets":[{"marketId":"qa:iron","referenceItems":8,"dropPercent":5}],
                 "marketRules":["minecraft:iron_ingot|100||qa:iron","minecraft:apple|3|coins|qa:missing|{qa:1b}"],
                 "priceRules":["minecraft:iron_ingot|10|fixed","minecraft:stick|3|fixture"]}
                """);
        SellBoxConfig.refresh(path);
        var previous = SellBoxConfig.rules();
        equal(4, previous.size());
        equal("fixture", previous.get(0).currency());
        equal("qa:iron", previous.get(0).marketId());
        equal("qa:missing", previous.get(1).marketId());
        equal("fixed", previous.get(2).currency());
        for (String bad : List.of(
                "{\"markets\":[{\"marketId\":\"qa:iron\",\"referenceItems\":0}]}",
                "{\"markets\":[{\"marketId\":\"qa:iron\"},{\"marketId\":\"qa:iron\"}]}",
                "{\"marketRules\":[null]}",
                "{\"marketRules\":[\"minecraft:apple|2|fixture|not-namespaced\"]}",
                "{\"marketRules\":{}}",
                "{\"marketRules\":[\"minecraft:stick|1||qa:iron\"],\"priceRules\":["
                        + String.join(",", java.util.Collections.nCopies(1024, "\"minecraft:stone|2\""))
                        + "],\"nbtMultipliers\":["
                        + String.join(",", java.util.Collections.nCopies(1024, "\"minecraft:apple|{}|2\"")) + "]}")) {
            Files.writeString(path, bad);
            SellBoxConfig.refresh(path);
            equal(previous, SellBoxConfig.rules());
            equal("fixture", SellBoxConfig.defaultCurrency());
        }
    }

}
