package cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Checks an inline LayerStructure at compile time. Its constructor must use a
 * StructureContext.Axis enum constant directly.
 * Layout values can use Java constant variables. A named expandable layer can
 * reference a private final field initialized with its complete builder chain
 * in the same class.
 */
@Target({ElementType.FIELD, ElementType.METHOD})
@Retention(RetentionPolicy.SOURCE)
public @interface CheckStringLayout {
    /** AUTO uses managed rules inside an IManagedStructureController and world rules elsewhere. */
    Mode mode() default Mode.AUTO;

    /** Optional total number of fixed slices in the layer sequence. */
    int fixedLayers() default -1;

    /** Required predicate symbols. Managed layouts require air or sky symbols in fixed slices. */
    char[] requiredConditions() default {};

    /** Symbols that require a block which obstructs skylight. */
    char[] opaqueParts() default {};

    /** Managed builder position in layout coordinates. Empty for a dynamic position. */
    int[] managerOffset() default {0, 0, -1};

    Facing[] facings() default {Facing.DOWN, Facing.UP, Facing.NORTH, Facing.SOUTH, Facing.WEST, Facing.EAST};

    enum Mode {AUTO, WORLD, MANAGED}

    enum Facing {DOWN, UP, NORTH, SOUTH, WEST, EAST}
}
