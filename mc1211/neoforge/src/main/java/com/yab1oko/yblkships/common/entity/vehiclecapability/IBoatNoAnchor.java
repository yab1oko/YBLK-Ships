package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.events.config.YblkShipsConfig;
import com.yab1oko.yblkships.physics.SailingOptions;

public interface IBoatNoAnchor {
    default boolean windShouldAffect() {
        return (Boolean)YblkShipsConfig.SERVER.windAffectsBoatsWithNoAnchor.get() || SailingOptions.current().windAffectsBoatsWithNoAnchor();
    }
}
