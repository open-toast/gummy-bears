/*
 * Copyright (c) 2026. Toast Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.toasttab.android.requiresapi;

import androidx.annotation.RequiresApi;

import java.time.Instant;
import java.util.Date;
import java.util.function.Supplier;

public class GuardedJavaTime {
    // java.time was added in API 26
    @RequiresApi(26)
    public Object now() {
        return Instant.now();
    }

    @RequiresApi(26)
    public Supplier<Object> lazily() {
        return () -> Instant.now();
    }

    public Object legacy() {
        return new Date();
    }
}
