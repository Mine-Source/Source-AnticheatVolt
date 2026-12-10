package com.sourcevolt.anticheatvolt.velocity;

import org.slf4j.Logger;

import com.google.inject.Inject;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.PluginContainer;
import com.velocitypowered.api.plugin.PluginManager;
import com.velocitypowered.api.proxy.ProxyServer;

/**
 * Branded Velocity entry point for Source AnticheatVolt.
 *
 * The legacy implementation is retained as the superclass during the
 * compatibility migration so existing initialization behavior is unchanged.
 *
 * @author Mine-Source
 */
@Plugin(id = "sourceanticheatvolt")
public final class SourceAnticheatVoltVelocity extends VelocityVolt {

    @Inject
    public SourceAnticheatVoltVelocity(ProxyServer server, Logger logger, PluginContainer container, PluginManager pluginManager) {
        super(server, logger, container, pluginManager);
    }
}
