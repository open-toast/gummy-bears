package com.toasttab.android.signature;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a stub that is only available starting at the given Android API level.
 *
 * On a method, the method is left out of signatures for lower API levels. On a class, the whole
 * stub class is left out; use this when the class being stubbed does not exist at lower API levels.
 */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface MinApi {
    int value();
}
