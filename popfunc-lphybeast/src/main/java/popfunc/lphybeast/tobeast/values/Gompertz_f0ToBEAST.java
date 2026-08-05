package popfunc.lphybeast.tobeast.values;

import beast.base.spec.inference.parameter.IntScalarParam;
import beast.base.spec.type.RealScalar;
import lphy.base.evolution.coalescent.populationmodel.GompertzPopulationFunction_f0;
import lphy.base.evolution.coalescent.populationmodel.GompertzPopulation_f0;
import lphy.core.model.Value;
import lphybeast.BEASTContext;
import lphybeast.ValueToBEAST;
import lphybeast.tobeast.values.ValueToParameter;
import popfunc.beast.evolution.populationmodel.GompertzGrowth_f0;

/**
 * Bridges LPhy's GompertzPopulation_f0 to BEAST's GompertzGrowth_f0,
 * handling optional NA via I_na just like ExponentialToBEAST.
 */
public class Gompertz_f0ToBEAST implements ValueToBEAST<GompertzPopulation_f0, GompertzGrowth_f0> {

    @Override
    public GompertzGrowth_f0 valueToBEAST(Value<GompertzPopulation_f0> lphyPopFuncVal, BEASTContext context) {

        GompertzPopulationFunction_f0 gen = (GompertzPopulationFunction_f0) lphyPopFuncVal.getGenerator();

        RealScalar<?> f0Param = context.getAsRealScalar(gen.getF0());
        RealScalar<?> bParam  = context.getAsRealScalar(gen.getB());
        RealScalar<?> N0Param = context.getAsRealScalar(gen.getN0());

        GompertzGrowth_f0 beastPopFunc = new GompertzGrowth_f0();
        beastPopFunc.setInputValue("f0", f0Param);
        beastPopFunc.setInputValue("b", bParam);
        beastPopFunc.setInputValue("N0", N0Param);

        Value<Double> naValue = gen.getNA();
        if (naValue != null && naValue.value() != null && naValue.value() > 0.0) {
            RealScalar<?> NAParam = context.getAsRealScalar(naValue);
            beastPopFunc.setInputValue("NA", NAParam);
        }

        // I_na was already converted to an IntScalarParam by the default IntegerValueToBEAST
        // (registered in context before this converter runs); retrieve that object directly
        // rather than coercing to Real, so the beast-base Input stays Int-typed.
        Value<Integer> iNaValue = gen.getI_na();
        if (iNaValue != null && iNaValue.value() != null) {
            IntScalarParam<?> iNaParam = (IntScalarParam<?>) context.getBEASTObject(iNaValue);
            beastPopFunc.setInputValue("I_na", iNaParam);
        }

        beastPopFunc.initAndValidate();
        ValueToParameter.setID(beastPopFunc, lphyPopFuncVal);

        return beastPopFunc;
    }

    @Override
    public Class<GompertzPopulation_f0> getValueClass() {
        return GompertzPopulation_f0.class;
    }

    @Override
    public Class<GompertzGrowth_f0> getBEASTClass() {
        return GompertzGrowth_f0.class;
    }
}
