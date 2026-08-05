package popfunc.lphybeast.tobeast.values;

import beast.base.spec.inference.parameter.IntScalarParam;
import beast.base.spec.type.RealScalar;
import lphy.base.evolution.coalescent.populationmodel.GompertzPopulationFunction_t50;
import lphy.base.evolution.coalescent.populationmodel.GompertzPopulation_t50;
import lphy.core.model.Value;
import lphybeast.BEASTContext;
import lphybeast.ValueToBEAST;
import lphybeast.tobeast.values.ValueToParameter;
import popfunc.beast.evolution.populationmodel.GompertzGrowth_t50;

/**
 * Bridges an LPhy GompertzPopulation_t50 (via GompertzPopulationFunction_t50)
 * to a BEAST GompertzGrowth_t50, including an optional ancestral population size NA
 * and indicator I_na (0 or 1).
 */
public class Gompertz_t50ToBEAST implements ValueToBEAST<GompertzPopulation_t50, GompertzGrowth_t50> {

    @Override
    public GompertzGrowth_t50 valueToBEAST(Value<GompertzPopulation_t50> lphyPopFuncVal, BEASTContext context) {

        GompertzPopulationFunction_t50 gen = (GompertzPopulationFunction_t50) lphyPopFuncVal.getGenerator();

        RealScalar<?> t50Param       = context.getAsRealScalar(gen.getT50());
        RealScalar<?> bParam         = context.getAsRealScalar(gen.getB());
        RealScalar<?> NInfinityParam = context.getAsRealScalar(gen.getNInfinity());

        RealScalar<?> NAParam = null;
        if (gen.getNA() != null && gen.getNA().value() != null) {
            NAParam = context.getAsRealScalar(gen.getNA());
        }

        GompertzGrowth_t50 beastPopFunc = new GompertzGrowth_t50();
        beastPopFunc.setInputValue("t50",       t50Param);
        beastPopFunc.setInputValue("b",         bParam);
        beastPopFunc.setInputValue("NInfinity", NInfinityParam);

        if (NAParam != null) {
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
    public Class<GompertzPopulation_t50> getValueClass() {
        return GompertzPopulation_t50.class;
    }

    @Override
    public Class<GompertzGrowth_t50> getBEASTClass() {
        return GompertzGrowth_t50.class;
    }
}
