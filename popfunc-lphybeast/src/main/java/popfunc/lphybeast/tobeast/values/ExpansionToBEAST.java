package popfunc.lphybeast.tobeast.values;

import beast.base.spec.inference.parameter.IntScalarParam;
import beast.base.spec.type.RealScalar;
import lphy.base.evolution.coalescent.populationmodel.ExpansionPopulation;
import lphy.base.evolution.coalescent.populationmodel.ExpansionPopulationFunction;
import lphy.core.model.Value;
import lphybeast.BEASTContext;
import lphybeast.ValueToBEAST;
import lphybeast.tobeast.values.ValueToParameter;
import popfunc.beast.evolution.populationmodel.ExpansionGrowth;

/**
 * ExpansionToBEAST converts an LPhy ExpansionPopulation model (with optional I_na logic)
 * to a BEAST ExpansionGrowth model that also supports an optional NA usage.
 */
public class ExpansionToBEAST implements ValueToBEAST<ExpansionPopulation, ExpansionGrowth> {

    @Override
    public ExpansionGrowth valueToBEAST(Value<ExpansionPopulation> lphyPopFuncVal, BEASTContext context) {

        ExpansionPopulationFunction gen = (ExpansionPopulationFunction) lphyPopFuncVal.getGenerator();

        RealScalar<?> NCParam = context.getAsRealScalar(gen.getNC());
        RealScalar<?> NAParam = context.getAsRealScalar(gen.getNA());
        RealScalar<?> rParam  = context.getAsRealScalar(gen.getR());
        RealScalar<?> xParam  = context.getAsRealScalar(gen.getX());

        // I_na was already converted to an IntScalarParam by the default IntegerValueToBEAST
        // (registered in context before this converter runs); retrieve that object directly
        // rather than coercing to Real, so the beast-base Input stays Int-typed.
        IntScalarParam<?> iNaParam = null;
        if (gen.getI_na() != null && gen.getI_na().value() != null) {
            iNaParam = (IntScalarParam<?>) context.getBEASTObject(gen.getI_na());
        }

        ExpansionGrowth beastPopFunc = new ExpansionGrowth();

        beastPopFunc.setInputValue("NC", NCParam);
        beastPopFunc.setInputValue("NA", NAParam);
        beastPopFunc.setInputValue("r",  rParam);
        beastPopFunc.setInputValue("x",  xParam);

        if (iNaParam != null) {
            beastPopFunc.setInputValue("I_na", iNaParam);
        }


        beastPopFunc.initAndValidate();

        ValueToParameter.setID(beastPopFunc, lphyPopFuncVal);

        return beastPopFunc;
    }

    @Override
    public Class<ExpansionPopulation> getValueClass() {
        return ExpansionPopulation.class;
    }

    @Override
    public Class<ExpansionGrowth> getBEASTClass() {
        return ExpansionGrowth.class;
    }
}
