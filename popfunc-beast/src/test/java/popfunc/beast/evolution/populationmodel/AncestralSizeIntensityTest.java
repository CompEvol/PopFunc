package popfunc.beast.evolution.populationmodel;

import beast.base.evolution.tree.Tree;
import beast.base.evolution.tree.TreeIntervals;
import beast.base.evolution.tree.TreeParser;
import beast.base.evolution.tree.coalescent.Coalescent;
import beast.base.evolution.tree.coalescent.PopulationFunction;
import beast.base.spec.domain.NonNegativeInt;
import beast.base.spec.domain.PositiveReal;
import beast.base.spec.domain.Real;
import beast.base.spec.inference.parameter.IntScalarParam;
import beast.base.spec.inference.parameter.RealScalarParam;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The intensity of ExponentialGrowth and ExpansionGrowth with an ancestral size NA, which is in
 * closed form: against a quadrature of 1/N written here, and through the coalescent density
 * against reference values.
 */
public class AncestralSizeIntensityTest {

    static RealScalarParam<PositiveReal> pos(double x) {
        return new RealScalarParam<>(x, PositiveReal.INSTANCE);
    }

    static ExponentialGrowth exponential(double n0, double r, double na) {
        ExponentialGrowth f = new ExponentialGrowth();
        f.initByName("N0", pos(n0), "GrowthRate", new RealScalarParam<>(r, Real.INSTANCE),
                "NA", pos(na), "I_na", new IntScalarParam<>(1, NonNegativeInt.INSTANCE));
        return f;
    }

    static ExpansionGrowth expansion(double nc, double r, double x, double na) {
        ExpansionGrowth f = new ExpansionGrowth();
        f.initByName("NC", pos(nc), "r", pos(r), "x", new RealScalarParam<>(x, Real.INSTANCE),
                "NA", pos(na), "I_na", new IntScalarParam<>(1, NonNegativeInt.INSTANCE));
        return f;
    }

    /** Composite Simpson's rule for the integral of 1/N over [a, b]. */
    static double quadrature(PopulationFunction f, double a, double b) {
        final int n = 20000;
        final double h = (b - a) / n;
        double sum = 1 / f.getPopSize(a) + 1 / f.getPopSize(b);
        for (int i = 1; i < n; i++) {
            sum += (i % 2 == 1 ? 4 : 2) / f.getPopSize(a + i * h);
        }
        return sum * h / 3;
    }

    static double coalescent(String newick, PopulationFunction f) {
        Tree tree = new TreeParser(newick, false);
        TreeIntervals intervals = new TreeIntervals();
        intervals.initByName("tree", tree);
        Coalescent c = new Coalescent();
        c.initByName("treeIntervals", intervals, "populationModel", f);
        return c.calculateLogP();
    }

    @Test
    public void exponentialIntensityIsTheIntegralOfOneOverN() {
        // the ancestral size below and above the present size
        double[][] params = {{1.3, 0.4, 0.2}, {0.8, 1.2, 2.0}, {5.0, 0.05, 1.0}, {1.0, 3.0, 0.01}};
        for (double[] p : params) {
            ExponentialGrowth f = exponential(p[0], p[1], p[2]);
            for (double t : new double[]{0.01, 0.5, 1.5, 4.0}) {
                assertEquals(quadrature(f, 0, t), f.getIntensity(t), 1e-10 * (1 + f.getIntensity(t)),
                        "N0=" + p[0] + " r=" + p[1] + " NA=" + p[2] + " t=" + t);
            }
        }
    }

    @Test
    public void exponentialIntensityAtSmallTimes() {
        // near 0 the intensity is t / N0 + r (N0 - NA) t^2 / (2 N0^2), to second order; the closed
        // form must not lose its digits to cancellation there
        final double n0 = 1.3, r = 0.4, na = 0.2;
        ExponentialGrowth f = exponential(n0, r, na);
        assertEquals(0.0, f.getIntensity(0.0), 0.0);
        for (double t : new double[]{1e-6, 1e-9, 1e-12}) {
            double expected = t / n0 + r * (n0 - na) * t * t / (2 * n0 * n0);
            assertEquals(expected, f.getIntensity(t), 1e-12 * expected, "t=" + t);
        }
    }

    @Test
    public void expansionIntensityIsTheIntegralOfOneOverN() {
        double[][] params = {{1.1, 0.7, 0.5, 0.3}, {2.0, 1.5, 0.2, 0.5}, {1.0, 0.1, 1.0, 0.9}};
        for (double[] p : params) {
            ExpansionGrowth f = expansion(p[0], p[1], p[2], p[3]);
            double x = p[2];
            // on the plateau
            assertEquals(0.5 * x / p[0], f.getIntensity(0.5 * x), 1e-15);
            for (double t : new double[]{x + 0.01, x + 0.5, x + 3.0}) {
                double expected = x / p[0] + quadrature(f, x, t);
                assertEquals(expected, f.getIntensity(t), 1e-10 * (1 + expected),
                        "NC=" + p[0] + " r=" + p[1] + " x=" + x + " NA=" + p[3] + " t=" + t);
            }
        }
    }

    @Test
    public void expansionIntensityJustAfterThePlateau() {
        // an age within rounding of x: the numerical integrator used before failed on this interval
        ExpansionGrowth f = expansion(1.1, 0.7, 0.5, 0.3);
        assertEquals(0.5 / 1.1, f.getIntensity(0.5000000000000001), 1e-15);
        assertEquals(0.5 / 1.1, f.getIntensity(0.5), 1e-15);
        assertEquals((0.5 + 1e-9) / 1.1, f.getIntensity(0.5 + 1e-9), 1e-15);
    }

    /**
     * Log-densities of the coalescent on labelled trees, from phylolean's reference programs
     * (https://github.com/CODEPhylo/phylolean), which are proved to compute the densities.
     */
    @Test
    public void coalescentDensityAgainstReferenceValues() {
        String three = "((A:1.0,B:1.0):0.5,C:1.5);";
        String five = "(((A:0.2,B:0.2):0.3,C:0.5):0.6,(D:0.4,E:0.4):0.7);";
        String dated3 = "((A:1.0,B:0.5):0.5,C:1.0);";
        assertEquals(-3.028969748176281, coalescent(three, exponential(1.3, 0.4, 0.2)), 1e-12);
        assertEquals(-3.768258834685362, coalescent(three, exponential(0.8, 1.2, 2.0)), 1e-12);
        assertEquals(-4.913639716222481, coalescent(five, exponential(0.8, 1.2, 2.0)), 1e-12);
        assertEquals(-2.372162827318234, coalescent(dated3, exponential(0.8, 1.2, 2.0)), 1e-12);
        assertEquals(-3.049635425097332, coalescent(three, expansion(1.1, 0.7, 0.5, 0.3)), 1e-12);
        // a coalescence at age 0.5000000000000001, with x = 0.5
        assertEquals(-3.909912551364035, coalescent(five, expansion(1.1, 0.7, 0.5, 0.3)), 1e-12);
        assertEquals(-1.685999061460968, coalescent(dated3, expansion(1.1, 0.7, 0.5, 0.3)), 1e-12);
    }
}
