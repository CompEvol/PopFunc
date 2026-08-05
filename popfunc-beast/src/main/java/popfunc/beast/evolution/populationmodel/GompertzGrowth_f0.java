package popfunc.beast.evolution.populationmodel;

import beast.base.core.*;
import beast.base.evolution.tree.Tree;
import beast.base.evolution.tree.coalescent.PopulationFunction;
import beast.base.spec.domain.NonNegativeInt;
import beast.base.spec.domain.PositiveReal;
import beast.base.spec.evolution.operator.AdaptableVarianceMultivariateNormalOperator;
import beast.base.spec.evolution.operator.UpDownOperator;
import beast.base.spec.inference.operator.Transform;
import beast.base.spec.type.IntScalar;
import beast.base.spec.type.RealScalar;
import org.apache.commons.math4.legacy.analysis.UnivariateFunction;
import org.apache.commons.math4.legacy.analysis.integration.IterativeLegendreGaussIntegrator;
import org.apache.commons.math4.legacy.exception.TooManyEvaluationsException;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Coalescent intervals for a Gompertz growing population with an optional ancestral size NA,
 * controlled by an indicator parameter I_na (0 or 1).
 * <p>
 * If I_na=0, the model ignores NA.
 * If I_na=1 and NA>0, the model uses a baseline ancestral population size in the Gompertz formula.
 */
@Description("Coalescent intervals for a Gompertz growing population with an optional ancestral size NA.")
public class GompertzGrowth_f0 extends PopulationFunction.Abstract implements Loggable,PopFuncWithUpDownOp,PopFuncWithAVMNOp {

    /**
     * Initial proportion of the carrying capacity.
     */
    public final Input<RealScalar<? extends PositiveReal>> f0Input = new Input<>(
            "f0",
            "Initial proportion of the carrying capacity.",
            Input.Validate.REQUIRED
    );

    /**
     * Growth rate parameter b, should be >= 0.
     */
    public final Input<RealScalar<? extends PositiveReal>> bInput = new Input<>(
            "b",
            "Growth rate of the population. Should be greater than 0.",
            Input.Validate.REQUIRED
    );

    /**
     * Initial population size N0.
     */
    public final Input<RealScalar<? extends PositiveReal>> N0Input = new Input<>(
            "N0",
            "Initial population size.",
            Input.Validate.REQUIRED
    );

    /**
     * Optional ancestral population size (NA). If I_na=1 and NA>0, use it in the extended Gompertz formula.
     */
    public final Input<RealScalar<? extends PositiveReal>> NAInput = new Input<>(
            "NA",
            "Ancestral population size (baseline). Must be >=0 and <= NInfinity.",
            Input.Validate.OPTIONAL
    );

    /**
     * Optional indicator parameter I_na: 0 or 1. If 1 and NA>0, we incorporate NA; otherwise ignore NA.
     */
    public final Input<IntScalar<? extends NonNegativeInt>> indicatorParameterInput = new Input<>(
            "I_na",
            "Indicator parameter: 0 or 1. If 1 and NA>0, the ancestral population size will be used.",
            Input.Validate.OPTIONAL
    );

    // bounds (f0/b/N0 >= 0) are now enforced by the domain (PositiveReal) of whatever param is
    // plugged in; the NA <= NInfinity and I_na <= 1 cross-parameter/upper-bound constraints are
    // no longer expressible here

    /**
     * Private helper to retrieve I_na (0 or 1). If not provided, defaults to 0.
     */
    private double getIndicatorValue() {
        if (indicatorParameterInput.get() == null) {
            return 0.0;
        }
        return indicatorParameterInput.get().get();
    }

    /**
     * Checks whether NA is actually being used (I_na=1 and NA>0).
     */
    private boolean isUsingNA() {
        return (getIndicatorValue() > 0.0 && getNA() > 0.0);
    }

    /**
     * Computes N_infinity = N0 / f0.
     * This is the carrying capacity that the population will approach as t -> infinity in a Gompertz model.
     *
     * @return NInfinity
     */
    public double getNInfinity() {
        return getN0() / getF0();
    }

    /**
     * Returns the initial proportion f0 (must be >0).
     */
    public double getF0() {
        return f0Input.get().get();
    }

    /**
     * Returns the growth rate b.
     */
    public double getGrowthRateB() {
        return bInput.get().get();
    }

    /**
     * Returns the initial population size N0.
     */
    public double getN0() {
        return N0Input.get().get();
    }

    /**
     * Returns the raw NA if provided, else 0.0.
     */
    private double getRawNA() {
        if (NAInput.get() != null) {
            return NAInput.get().get();
        }
        return 0.0;
    }

    /**
     * Returns the effective NA.
     * If I_na=0, or NA <= 0, then 0. Otherwise the raw NA.
     */
    public double getNA() {
        double rawNA = getRawNA();
        if (getIndicatorValue() == 1.0 && rawNA > 0.0) {
            return rawNA;
        }
        return 0.0;
    }

    @Override
    public List<String> getParameterIds() {
        List<String> ids = new ArrayList<>();
        if (f0Input.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) f0Input.get()).getID());
        }
        if (bInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) bInput.get()).getID());
        }
        if (N0Input.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) N0Input.get()).getID());
        }
        if (NAInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) NAInput.get()).getID());
        }
        if (indicatorParameterInput.get() instanceof BEASTInterface) {
            ids.add(((BEASTInterface) indicatorParameterInput.get()).getID());
        }
        return ids;
    }

    /**
     * Returns the population size at time t according to the Gompertz model.
     * <p>
     * If isUsingNA() => extended formula with baseline NA:
     * <pre>
     *   N(t) = (N0 - NA)*exp( log((N∞ - NA)/(N0 - NA)) * (1 - exp(b*t)) ) + NA
     * </pre>
     * else => original Gompertz formula:
     * <pre>
     *   N(t) = N0 * exp( log(N∞/N0) * (1 - exp(b*t)) )
     * </pre>
     * @param t The time (>=0).
     * @return  The population size at time t.
     */
    @Override
    public double getPopSize(double t) {
        double b = getGrowthRateB();
        double N0 = getN0();
        double f0 = getF0();
        double NInfinity = N0 / f0;
        double NA = getNA();

        if (isUsingNA()) {
            // Extended Gompertz formula with baseline NA
            double numerator   = NInfinity - NA;
            double denominator = N0 - NA;
            double logRatio    = Math.log(numerator / denominator);
            double exponent    = (1 - Math.exp(b * t)) * logRatio;
            return (N0 - NA) * Math.exp(exponent) + NA;
        } else {
            // Original Gompertz formula
            double logRatio = Math.log(NInfinity / N0);
            double exponent = (1 - Math.exp(b * t)) * logRatio;
            return N0 * Math.exp(exponent);
        }
    }

    /**
     * Calculates the coalescent intensity by integrating 1/N(t) from 0 to t (numerical).
     */
    @Override
    public double getIntensity(double t) {
        if (t == 0) return 0;
        UnivariateFunction function = time -> 1 / Math.max(getPopSize(time), 1e-20);
        IterativeLegendreGaussIntegrator integrator = new IterativeLegendreGaussIntegrator(5, 1.0e-12, 1.0e-8, 2, 10000);
        double intensity = 0;
        try {
            intensity = integrator.integrate(100000, function, 0, t);
        } catch (TooManyEvaluationsException ex) {
            return intensity;
        }
        return intensity;
    }

    @Override
    public double getInverseIntensity(double x) {
        // Not implemented
        return 0.0;
    }

    @Override
    public void init(PrintStream printStream) {
        // Header for logging
        printStream.println("# Step\tf0\tNInfinity\tb\tNA\tI_na");
    }

    @Override
    public void log(long step, PrintStream printStream) {
        printStream.println(step + "\t" + getF0() + "\t" + getNInfinity()
                + "\t" + getGrowthRateB() + "\t" + getRawNA()
                + "\t" + (int) getIndicatorValue());
    }

    @Override
    public void close(PrintStream printStream) {
        printStream.println("# End of log");
    }

    @Override
    public UpDownOperator getUpDownOperator1(Tree tree) {
        UpDownOperator upDownOperator = new UpDownOperator();
        String idStr = getID() + "Up" + tree.getID() + "DownOperator1";
        upDownOperator.setID(idStr);
        upDownOperator.setInputValue("scaleFactor", 0.75);
        upDownOperator.setInputValue("weight", 3.0);
        upDownOperator.setInputValue("up", f0Input.get());
        upDownOperator.setInputValue("down", tree);
        upDownOperator.initAndValidate();
        return upDownOperator;
    }
    @Override
    public UpDownOperator getUpDownOperator2(Tree tree) {
        UpDownOperator upDownOperator = new UpDownOperator();
        String idStr = getID() + "Up" + tree.getID() + "DownOperator2";
        upDownOperator.setID(idStr);
        upDownOperator.setInputValue("scaleFactor", 0.75);
        upDownOperator.setInputValue("weight", 3.0);
        upDownOperator.setInputValue("up", bInput.get());
        upDownOperator.setInputValue("down", tree);
        upDownOperator.initAndValidate();
        return upDownOperator;
    }

    @Override
    public AdaptableVarianceMultivariateNormalOperator getAVMNOperator(Tree tree) {

        AdaptableVarianceMultivariateNormalOperator avmnOp = new AdaptableVarianceMultivariateNormalOperator();
        String opID = getID() + "AVMNOperator";
        avmnOp.setID(opID);

        avmnOp.setInputValue("beta", 0.05);
        avmnOp.setInputValue("burnin", 400);
        avmnOp.setInputValue("initial", 800);
        avmnOp.setInputValue("weight", 2.0);

        Transform.LogitTransform f0Transform = new Transform.LogitTransform();
        f0Transform.setID("f0Transform");
        f0Transform.setInputValue("f", f0Input.get());

        f0Transform.initAndValidate();

        Transform.LogTransform bTransform = new Transform.LogTransform();
        bTransform.setID("bTransform");
        bTransform.setInputValue("f", bInput.get());

        bTransform.initAndValidate();

        List<Transform> transforms = new ArrayList<>();
        transforms.add(f0Transform);
        transforms.add(bTransform);

        avmnOp.setInputValue("transformations", transforms);

        avmnOp.initAndValidate();

        return avmnOp;
    }

}

