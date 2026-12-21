# Standard Desugared APIs

Contains stubs for APIs desugared by vanilla D8 in AGP 3.x+ without core library desugaring.

A stub that D8 only desugars from a certain API level is annotated with `@MinApi`, on the method or on
the whole stub class. It is then left out of the signatures, and of the generated test callers, for
lower API levels.
