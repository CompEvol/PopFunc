package popfunc.lphybeast.tobeast.values;

import beast.base.spec.inference.parameter.IntScalarParam;
import beast.base.spec.type.RealScalar;
import lphy.base.evolution.coalescent.populationmodel.ExponentialPopulation;
import lphy.base.evolution.coalescent.populationmodel.ExponentialPopulationFunction;
import lphy.core.model.Value;
import lphybeast.BEASTContext;
import lphybeast.ValueToBEAST;
import lphybeast.tobeast.values.ValueToParameter;
import popfunc.beast.evolution.populationmodel.ExponentialGrowth;

/**
 * Bridges LPhy's ExponentialPopulation to BEAST's ExponentialGrowth model.
 */
public class ExponentialToBEAST implements ValueToBEAST<ExponentialPopulation, ExponentialGrowth> {

    @Override
    public ExponentialGrowth valueToBEAST(Value<ExponentialPopulation> lphyPopFuncVal, BEASTContext context) {

        ExponentialPopulationFunction gen = (ExponentialPopulationFunction) lphyPopFuncVal.getGenerator();

        RealScalar<?> growthRateParam = context.getAsRealScalar(gen.getGrowthRate());
        RealScalar<?> n0Param = context.getAsRealScalar(gen.getN0());

        ExponentialGrowth beastPopFunc = new ExponentialGrowth();

        beastPopFunc.setInputValue("GrowthRate", growthRateParam);
        beastPopFunc.setInputValue("N0", n0Param);

        Value<Double> naValue = gen.getNA();
        if (naValue != null && naValue.value() != null && naValue.value() > 0.0) {
            RealScalar<?> NAParam = context.getAsRealScalar(naValue);
            beastPopFunc.setInputValue("NA", NAParam);
        }

        // I_na was already converted to an IntScalarParam by the default IntegerValueToBEAST
        // (registered in context before this converter runs); retrieve that object directly
        // rather than coercing to Real, so the beast-base Input stays Int-typed.
        Value<Integer> iNaValue = gen.getI_na();
        IntScalarParam<?> iNaParam = (IntScalarParam<?>) context.getBEASTObject(iNaValue);

        beastPopFunc.setInputValue("I_na", iNaParam);

        beastPopFunc.initAndValidate();

        ValueToParameter.setID(beastPopFunc, lphyPopFuncVal);

        return beastPopFunc;
    }

    @Override
    public Class<ExponentialPopulation> getValueClass() {
        return ExponentialPopulation.class;
    }

    @Override
    public Class<ExponentialGrowth> getBEASTClass() {
        return ExponentialGrowth.class;
    }
}
