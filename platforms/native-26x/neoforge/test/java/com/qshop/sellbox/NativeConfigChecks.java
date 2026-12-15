package com.qshop.sellbox;


import java.nio.file.Path;

/** Java 25 native codec and domain fixtures. Real native transfers, menu clicks and wallet integration are tested separately. */
import static com.qshop.sellbox.NativeSellBoxChecks.*;

final class NativeConfigChecks {
    static void run(Path ignored) {
        ok(SellBoxConfig.SPEC != null, "NeoForge config specification");
    }
}
