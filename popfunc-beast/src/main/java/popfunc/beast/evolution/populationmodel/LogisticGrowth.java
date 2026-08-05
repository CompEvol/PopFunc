package popfunc.beast.evolution.populationmodel;

import beast.base.core.*;
import beast.base.evolution.tree.coalescent.PopulationFunction;
import beast.base.spec.domain.NonNegativeReal;
import beast.base.spec.domain.PositiveReal;
import beast.base.spec.type.RealScalar;
import org.apache.commons.math4.legacy.analysis.UnivariateFunction;
import org.apache.commons.math4.legacy.analysis.integration.IterativeLegendreGaussIntegrator;
import org.apache.commons.math4.legacy.exception.TooManyEvaluationsException;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Coalescent intervals for a logistic growing population with an optional NA.
 * <p>
 * The model is:
 * <ul>
 *   <li>If I_na = 0, ignore NA and use logistic growth from 0 up to carrying capacity (nCarryingCapacity).</li>
 *   <li>If I_na = 1 and NA > 0, population transitions from NA at t << t50 up to nCarryingCapacity, following logistic growth.</li>
 *   <li>If I_na = 1 but NA <= 0, effectively ignore NA (same as I_na=0).</li>
 * </ul>
 */
@Description("Coalescent intervals for a logistic growing population with optional NA and a 0/1 indicator I_na.")
public class LogisticGrowth extends PopulationFunction.Abstract implements Loggable {

    // Required parameters
    public final Input<RealScalar<? extends NonNegativeReal>> t50Input = new Input<>(
            "t50",
            "The time at which the population reaches half of its carrying capacity.",
            Input.Validate.REQUIRED
    );
    public final Input<RealScalar<? extends PositiveReal>> nCarryingCapacityInput = new Input<>(
            "nCarryingCapacity",
            "The carrying capacity of the population.",
            Input.Validate.REQUIRED
    );
    public final Input<RealScalar<? extends NonNegativeReal>> bInput = new Input<>(
            "b",
            "The logistic growth rate of the population.",
            Input.Validate.REQUIRED
    );

    // Optional parameters
    public final Input<RealScalar<? extends NonNegativeReal>> NAInput = new Input<>(
            "NA",
            "The ancestral population size. Must be between 0 and nCarryingCapacity.",
            Input.Validate.OPTIONAL
    );

    /**
     * I_na: 0 or 1. If 0 => ignore NA, If 1 => use NA if NA>0.
     * Optional; defaults to 1 if not provided.
     */
    public final Input<RealScalar<? extends NonNegativeReal>> iNaInput = new Input<>(
            "I_na",
            "Indicator for using NA. 0 or 1. If 0 => ignore NA, if 1 => use NA if NA>0.",
            Input.Validate.OPTIONAL
    );

    public LogisticGrowth() {
        // Default constructor
    }

    // bounds (t50/b >= 0, nCarryingCapacity > 0, 0 <= NA, 0 <= I_na) are now enforced by the
    // domain (NonNegativeReal / PositiveReal) of whatever param is plugged in; the NA <= nCarryingCapacity
    // and I_na <= 1 cross-parameter/upper-bound constraints are no longer expressible here

    @Override
    public List<String> getParameterIds() {
        List<String> ids = new ArrayList<>();
        if (t50Input.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) t50Input.get()).getID());
        }
        if (nCarryingCapacityInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) nCarryingCapacityInput.get()).getID());
        }
        if (bInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) bInput.get()).getID());
        }
        if (NAInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) NAInput.get()).getID());
        }
        if (iNaInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) iNaInput.get()).getID());
        }
        return ids;
    }

    /** @return logistic carrying capacity K */
    public double getNCarryingCapacity() {
        return nCarryingCapacityInput.get().get();
    }

    /** @return logistic growth rate b */
    public double getGrowthRateB() {
        return bInput.get().get();
    }

    /** @return logistic midpoint t50 */
    public double getT50() {
        return t50Input.get().get();
    }

    /**
     * Returns the raw NA from input if available.
     * Actual usage depends on I_na.
     */
    public double getRawNA() {
        if (NAInput.get() != null) {
            return NAInput.get().get();
        }
        return 0.0;
    }

    /**
     * Returns the indicator I_na (0 or 1).
     * If not provided or can't parse, default is 1.
     */
    public double getI_na() {
        if (iNaInput.get() == null) {
            return 1.0;
        }
        return iNaInput.get().get();
    }

    /**
     * Returns the effective NA based on I_na logic:
     * <ul>
     *   <li>If I_na=0 => return 0.0</li>
     *   <li>If I_na=1 => return raw NA if >0, else 0.0</li>
     * </ul>
     */
    public double getEffectiveNA() {
        double i_na = getI_na();
        if (i_na == 0.0) {
            // user doesn't want to use NA
            return 0.0;
        }
        double NA = getRawNA();
        return (NA > 0.0) ? NA : 0.0;
    }

    /**
     * The logistic population size function:
     * <pre>
     *   If effective NA > 0:
     *     N(t) = NA + (K - NA) / [1 + exp(b*(t - t50))]
     *   Else
     *     N(t) = K / [1 + exp(b*(t - t50))]
     * </pre>
     */
    @Override
    public double getPopSize(double t) {
        double b = getGrowthRateB();
        double K = getNCarryingCapacity();
        double t50 = getT50();
        double NA = getEffectiveNA();

        if (NA > 0.0) {
            return NA + (K - NA) / (1.0 + Math.exp(b * (t - t50)));
        } else {
            return K / (1.0 + Math.exp(b * (t - t50)));
        }
    }

    /**
     * Returns the coalescent intensity:
     *   Intensity(t) = ∫(0 to t) [1 / N(u)] du
     * via numerical integration.
     */
    @Override
    public double getIntensity(double t) {
        if (t <= 0.0) {
            return 0.0;
        }
        UnivariateFunction integrand = time -> 1.0 / Math.max(getPopSize(time), 1e-20);
        IterativeLegendreGaussIntegrator integrator = new IterativeLegendreGaussIntegrator(
                5, 1.0e-12, 1.0e-8, 2, 10000
        );
        double intensity = 0.0;
        try {
            intensity = integrator.integrate(100000, integrand, 0, t);
        } catch (TooManyEvaluationsException ex) {
            // If numerical integration fails, return partial result or handle error
            return intensity;
        }
        return intensity;
    }

    /**
     * Inverse intensity is not implemented for logistic growth in this model.
     */
    @Override
    public double getInverseIntensity(double x) {
        return 0.0;
    }

    @Override
    public void init(PrintStream printStream) {
        printStream.println("# step\tt50\tK\tb\tNA\ti_na");
    }

    @Override
    public void log(long step, PrintStream printStream) {
        printStream.println(step + "\t" + getT50()
                + "\t" + getNCarryingCapacity()
                + "\t" + getGrowthRateB()
                + "\t" + getRawNA()
                + "\t" + getI_na());
    }

    @Override
    public void close(PrintStream printStream) {
        printStream.println("# End of logistic growth log");
    }
}
