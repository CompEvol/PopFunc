package popfunc.lphybeast.tobeast.values;

import beast.base.spec.type.RealScalar;
import lphy.base.evolution.coalescent.populationmodel.LogisticPopulation;
import lphy.base.evolution.coalescent.populationmodel.LogisticPopulationFunction;
import lphy.core.model.Value;
import lphybeast.BEASTContext;
import lphybeast.ValueToBEAST;
import lphybeast.tobeast.values.ValueToParameter;
import popfunc.beast.evolution.populationmodel.LogisticGrowth;

/**
 * Bridges LPhy's LogisticPopulation to BEAST's LogisticGrowth model.
 */
public class LogisticToBEAST implements ValueToBEAST<LogisticPopulation, LogisticGrowth> {

    @Override
    public LogisticGrowth valueToBEAST(Value<LogisticPopulation> lphyPopFuncVal, BEASTContext context) {

        // 1. Get the LogisticPopulationFunction generator from the LPhy Value
        LogisticPopulationFunction gen = (LogisticPopulationFunction) lphyPopFuncVal.getGenerator();

        // 2. Convert LPhy parameters to BEAST spec scalars
        RealScalar<?> bParam = context.getAsRealScalar(gen.getB());
        RealScalar<?> carryingCapacityParam = context.getAsRealScalar(gen.getNCarryingCapacity());
        RealScalar<?> t50Param = context.getAsRealScalar(gen.getT50());

        // 3. Create a new LogisticGrowth model in BEAST
        LogisticGrowth beastPopFunc = new LogisticGrowth();

        // 4. Set required inputs: b, nCarryingCapacity, t50
        beastPopFunc.setInputValue("b", bParam);
        beastPopFunc.setInputValue("nCarryingCapacity", carryingCapacityParam);
        beastPopFunc.setInputValue("t50", t50Param);

        // 5. If NA > 0, convert and set it
        Value<Double> naValue = gen.getNA();
        if (naValue != null && naValue.value() != null && naValue.value() > 0.0) {
            RealScalar<?> naParam = context.getAsRealScalar(naValue);
            beastPopFunc.setInputValue("NA", naParam);
        }

        // bounds (0<=I_na<=1) are enforced by domain in the beast-base class; upper bound
        // is no longer expressible at construction time here, see popfunc-beast TODOs
        Value<Integer> iNaValue = gen.getI_na();
        if (iNaValue != null && iNaValue.value() != null) {
            RealScalar<?> iNaParam = context.getAsRealScalar(iNaValue);
            beastPopFunc.setInputValue("I_na", iNaParam);
        }


        // 7. Validate and set ID
        beastPopFunc.initAndValidate();
        ValueToParameter.setID(beastPopFunc, lphyPopFuncVal);

        return beastPopFunc;
    }

    @Override
    public Class<LogisticPopulation> getValueClass() {
        return LogisticPopulation.class;
    }

    @Override
    public Class<LogisticGrowth> getBEASTClass() {
        return LogisticGrowth.class;
    }
}
