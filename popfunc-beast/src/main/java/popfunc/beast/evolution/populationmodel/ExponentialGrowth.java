package popfunc.beast.evolution.populationmodel;

import beast.base.core.*;
import beast.base.evolution.tree.coalescent.PopulationFunction;
import beast.base.spec.domain.NonNegativeInt;
import beast.base.spec.domain.PositiveReal;
import beast.base.spec.domain.Real;
import beast.base.spec.type.IntScalar;
import beast.base.spec.type.RealScalar;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/**
 * A population model representing exponential growth dynamics with an optional ancestral population size.
 * <p>
 * The model can work in two modes depending on the indicator I_na:
 * <ul>
 *   <li>If I_na = 0: The model does not use an ancestral population size (NA). The population size evolves as N(t) = N0 * exp(-r * t).</li>
 *   <li>If I_na = 1 and NA > 0: The model incorporates an ancestral population size NA, resulting in a population size function:
 *       N(t) = (N0 - NA) * exp(-r * t) + NA.</li>
 * </ul>
 * When the growth rate r = 0, the population size is constant (either N0 if I_na=0 or NA if I_na=1 and NA>0).
 *
 * The intensity is in closed form in both modes. With NA,
 * ∫(0 to t) du / N(u) = (r t + log(N(t) / N0)) / (r NA).
 */
@Description("Coalescent intervals for an exponentially growing population with an optional ancestral population size parameter.")
public class ExponentialGrowth extends PopulationFunction.Abstract implements Loggable {

    // Inputs for parameters
    final public Input<RealScalar<? extends PositiveReal>> popSizeParameterInput = new Input<>(
            "N0",
            "Present-day population size. Defaults to 1.0 if not specified.",
            Input.Validate.OPTIONAL
    );

    final public Input<RealScalar<? extends Real>> growthRateParameterInput = new Input<>(
            "GrowthRate",
            "Growth rate of the exponential model. A value of zero means constant population size.",
            Input.Validate.OPTIONAL
    );

    final public Input<RealScalar<? extends PositiveReal>> ancestralPopulationParameterInput = new Input<>(
            "NA",
            "Ancestral population size. Used only if I_na=1 and NA>0.",
            Input.Validate.OPTIONAL
    );

    final public Input<IntScalar<? extends NonNegativeInt>> indicatorParameterInput = new Input<>(
            "I_na",
            "Indicator parameter: 0 or 1. If I_na=1 and NA>0, the ancestral population size will be used.",
            Input.Validate.OPTIONAL
    );

    // bounds/clamping are now enforced by the domain (PositiveReal / NonNegativeInt) of whatever
    // param is plugged in; the upper=1 clamp on I_na is no longer expressible here — TODO: check VectorElement usage

    /**
     * Retrieves the indicator I_na.
     * @return 0.0 or 1.0 depending on I_na parameter; if not set, returns 0.0.
     */
    private double getIndicatorValue() {
        if (indicatorParameterInput.get() == null) {
            return 0.0;
        }
        return indicatorParameterInput.get().get();
    }

    /**
     * Present-day population size N0.
     */
    public double getN0() {
        return popSizeParameterInput.get() != null ? popSizeParameterInput.get().get() : 1.0;
    }

    /**
     * Ancestral population size NA.
     * If I_na=1, the model may use NA if NA > 0.
     */
    public double getNA() {
        double naValue = 0.0;
        if (ancestralPopulationParameterInput.get() != null) {
            naValue = ancestralPopulationParameterInput.get().get();
        }
        return getIndicatorValue() * naValue;
    }

    /**
     * Exponential growth rate.
     */
    public double getGrowthRate() {
        return growthRateParameterInput.get() != null ? growthRateParameterInput.get().get() : 0.0;
    }

    /**
     * Checks if the ancestral population size should be used.
     */
    public boolean isUsingNA() {
        return getNA() > 0.0;
    }

    /**
     * Returns the population size at time t.
     * @param t time (>=0)
     * @return population size at time t
     */
    @Override
    public double getPopSize(double t) {
        final double r = getGrowthRate();
        final double N0 = getN0();
        final double NA = getNA();

        // Handle the constant case
        if (r == 0.0) {
            return isUsingNA() ? NA : N0;
        }

        // When using NA, population size transitions from N0 at t=0 towards NA as t increases.
        if (isUsingNA()) {
            // N(t) = (N0 - NA)*exp(-r*t) + NA
            return (N0 - NA) * Math.exp(-r * t) + NA;
        } else {
            // Standard exponential decay: N(t) = N0*exp(-r*t)
            return N0 * Math.exp(-r * t);
        }
    }

    /**
     * Returns the coalescent intensity at time t:
     * Intensity(t) = ∫(0 to t) (1/N(u)) du.
     * @param t time
     * @return intensity at time t
     */
    @Override
    public double getIntensity(double t) {
        if (t <= 0.0) {
            return 0.0;
        }

        if (isUsingNA()) {
            final double r = getGrowthRate();
            final double N0 = getN0();
            final double NA = getNA();
            if (r == 0.0) {
                // getPopSize is the constant NA at r = 0
                return t / NA;
            }
            // N(u) = (N0 - NA) e^{-r u} + NA, so 1/N(u) = e^{r u} / ((N0 - NA) + NA e^{r u}) and
            // the integral is log(((N0 - NA) + NA e^{r t}) / N0) / (r NA) = (r t + log(N(t) / N0)) / (r NA),
            // with log(N(t) / N0) = log1p((N0 - NA) (e^{-r t} - 1) / N0)
            return (r * t + Math.log1p((N0 - NA) * Math.expm1(-r * t) / N0)) / (r * NA);
        } else {
            // If not using NA, we have simpler formulas:
            final double r = getGrowthRate();
            final double N0 = getN0();

            if (r == 0.0) {
                // Integral of 1/N0 from 0 to t = t/N0
                return t / N0;
            } else {
                // Integral of exp(r*u)/(N0) from 0 to t = (exp(r*t)-1)/(r*N0)
                return (Math.exp(r * t) - 1.0) / (r * N0);
            }
        }
    }

    /**
     * Inverse intensity is not implemented in this model.
     */
    @Override
    public double getInverseIntensity(double v) {
        // Not implemented
        return 0;
    }

    /**
     * Returns a list of parameter IDs involved in this model.
     */
    @Override
    public List<String> getParameterIds() {
        List<String> ids = new ArrayList<>();
        if (popSizeParameterInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) popSizeParameterInput.get()).getID());
        }
        if (growthRateParameterInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) growthRateParameterInput.get()).getID());
        }
        if (ancestralPopulationParameterInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) ancestralPopulationParameterInput.get()).getID());
        }
        if (indicatorParameterInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) indicatorParameterInput.get()).getID());
        }
        return ids;
    }

    @Override
    public void init(PrintStream printStream) {
        // No initialization required
    }

    @Override
    public void log(long l, PrintStream printStream) {
        // No logging performed by this model
    }

    @Override
    public void close(PrintStream printStream) {
        // No resources to close
    }
}
