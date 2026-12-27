package io.github.dawncraft.desktopaddons.service;

interface IPrivilegeService {
    void destroy() = 16777114;
    String getSystemProperty(String key, String def) = 1;
    void setSystemProperty(String key, String value) = 2;
    void pokeSystemProps() = 3;
    @nullable String getGlobalSetting(String key) = 4;
    boolean setProviderHeld(boolean held) = 5;
}
