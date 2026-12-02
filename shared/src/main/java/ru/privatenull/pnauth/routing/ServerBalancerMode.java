package ru.privatenull.pnauth.routing;

public enum ServerBalancerMode {
    LEAST_PLAYERS,
    LOWEST_LOAD_PERCENT,
    FIRST_AVAILABLE,
    ROUND_ROBIN,
    RANDOM,
    FILLING
}
