# Commons Math 3 → Commons Math 4 (legacy)

Notes on a small but easy-to-miss part of the BEAST3 migration: five classes under
`popfunc-beast` used to import from `org.apache.commons.math3`, and BEAST3 doesn't ship
that library at all anymore.

## What changed and why

BEAST2 packages commonly reach for Apache Commons Math 3 for numerical work —
integrators, root finders, that kind of thing. BEAST3 dropped it entirely because it
isn't modular (no `module-info.java`, so it can't be declared as a dependency in a JPMS
`module-info.java`). In its place, BEAST3 uses **Commons Math 4's "legacy" API**
(`org.apache.commons.math4.legacy`), which is essentially the same Commons Math 3 classes,
repackaged with proper module descriptors so they work under Java's module system.

The practical effect: any file that still imports `org.apache.commons.math3.*` won't
compile against BEAST3's `beast-base`, because that package simply isn't on the
classpath anymore.

The good news is the fix is mechanical. In every file we touched, only the import's
package prefix changed — the class names, constructors, method signatures, and call
sites are all identical:

```
org.apache.commons.math3.X   →   org.apache.commons.math4.legacy.X
```

## Which files were affected

All five live under `popfunc-beast/src/main/java/popfunc/beast/evolution/populationmodel/`,
and all five use the same pattern: a numerical integrator to compute coalescent intensity
(∫ 1/N(t) dt) when the population size function has no closed-form integral.

| File | What it needed |
|---|---|
| `ExponentialGrowth.java` | `UnivariateFunction`, `IterativeLegendreGaussIntegrator` |
| `ExpansionGrowth.java` | same two |
| `LogisticGrowth.java` | + `TooManyEvaluationsException` |
| `GompertzGrowth_f0.java` | + `TooManyEvaluationsException` |
| `GompertzGrowth_t50.java` | + `TooManyEvaluationsException` |

None of the `popfunc-lphybeast` files touch Commons Math directly.

## The actual diff, per import

```diff
-import org.apache.commons.math3.analysis.UnivariateFunction;
-import org.apache.commons.math3.analysis.integration.IterativeLegendreGaussIntegrator;
-import org.apache.commons.math3.exception.TooManyEvaluationsException;
+import org.apache.commons.math4.legacy.analysis.UnivariateFunction;
+import org.apache.commons.math4.legacy.analysis.integration.IterativeLegendreGaussIntegrator;
+import org.apache.commons.math4.legacy.exception.TooManyEvaluationsException;
```

Everything below the import line was untouched, for example:

```java
UnivariateFunction integrand = t -> 1.0 / Math.max(getPopSize(t), 1e-20);
IterativeLegendreGaussIntegrator integrator =
        new IterativeLegendreGaussIntegrator(5, 1.0e-12, 1.0e-8, 2, 10000);
try {
    return integrator.integrate(100000, integrand, 0, t);
} catch (TooManyEvaluationsException ex) {
    return intensity; // unchanged
}
```

## The two other pieces

**`pom.xml`** — no change needed. `commons-math4-legacy` comes in transitively through
`beast-base` (it's a normal compile-scope dependency there, not optional), so once your
pom already depends on `beast-base` you already have it on the classpath.

**`module-info.java`** — this does need an explicit line, since JPMS module visibility is
separate from the Maven classpath. `analysis`/`analysis.integration` and `exception` live
in different sub-modules, so both are needed:

```java
requires org.apache.commons.math4.legacy;
requires org.apache.commons.math4.legacy.exception;
```

## If you hit this again elsewhere in the codebase

```bash
grep -rl "org\.apache\.commons\.math3\." src/main/java src/test/java
```

Anything that comes back needs the same prefix swap. If a class doesn't compile after
that, it's worth double-checking it's genuinely a `math3`→`math4.legacy` issue and not
something else (e.g. a class that moved into `beast.base.spec.*`) — in every case we've
seen so far the API itself was identical, but that's not a guarantee for every class in
the library.
