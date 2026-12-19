package com.mcwealth.mod.command;

public record CommandConfig(
        boolean wealth,
        boolean wealthGraph,
        boolean wealthCompare,
        boolean wealthPay,
        boolean wealthEconomy,
        boolean wealthDiscord,
        boolean wealthReload,
        boolean forbes
) {
    public static CommandConfig defaults() {
        return new CommandConfig(true, true, true, true, true, true, true, true);
    }

    public boolean anyWealthSubcommandEnabled() {
        return wealth || wealthGraph || wealthCompare || wealthPay || wealthEconomy || wealthDiscord || wealthReload;
    }
}
