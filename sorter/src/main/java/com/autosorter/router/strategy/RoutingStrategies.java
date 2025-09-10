package com.autosorter.router.strategy;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public final class RoutingStrategies{
    private static final Map<String, Supplier<RoutingStrategy>> FACTORY = new HashMap<>();

    static{
        register("default", DefaultStrategy::new);
        register("balanced", BalancedRoundRobinStrategy::new);
    }

    public static void register(String id, Supplier<RoutingStrategy> ctor){
        FACTORY.put(id.toLowerCase(), ctor);
    }

    public static RoutingStrategy create(String id){
        if(id == null || id.isEmpty())
            return null;
        Supplier<RoutingStrategy> ctor = FACTORY.get(id.toLowerCase());
        return ctor != null ? ctor.get() : null;
    }

    public static Set<String> allIds(){
        return FACTORY.keySet();
    }
}
