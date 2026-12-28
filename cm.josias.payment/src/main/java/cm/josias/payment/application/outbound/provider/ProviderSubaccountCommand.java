package cm.josias.payment.application.outbound.provider;

import java.math.BigDecimal;

/** Generic merchant subaccount creation command for settlement split capabilities. */
public record ProviderSubaccountCommand(
    String accountBank,
    String accountNumber,
    String businessName,
    String businessEmail,
    String businessMobile,
    String country,
    String splitType,
    BigDecimal splitValue) {}
