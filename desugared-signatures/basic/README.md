# Standard Desugared APIs

Contains stubs for APIs desugared by vanilla D8 in AGP 3.x+ without core library desugaring.

A stub that D8 only desugars from a certain API level is annotated with `@MinApi`, on the method or on
the whole stub class. It is then left out of the signatures, and of the generated test callers, for
lower API levels.

## Stub naming

A stub for a `java.*` or `javax.*` class cannot be declared under its real name, so it is declared
as `desugar.<package>.Desugar<Class>`, e.g. `desugar.java.lang.DesugarMath` for `java.lang.Math`, and
renamed when the signatures are built.

A stub for an `android.*` class is declared under its real name, e.g. `android.content.res.TypedArray`.

In both cases, the methods and fields of the stub are merged into the class from the Android SDK, if
there is one. Constructors of a stub are ignored.
