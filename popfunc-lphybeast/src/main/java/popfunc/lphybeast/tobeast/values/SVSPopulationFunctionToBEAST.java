package popfunc.lphybeast.tobeast.values;

import beast.base.spec.inference.parameter.IntScalarParam;
import lphy.base.evolution.coalescent.PopulationFunction;
import lphy.base.evolution.coalescent.populationmodel.SVSPopulation;
import lphy.base.evolution.coalescent.populationmodel.SVSPopulationFunction;
import lphy.core.model.GraphicalModelNode;
import lphy.core.model.Value;
import lphybeast.BEASTContext;
import lphybeast.ValueToBEAST;
import lphybeast.tobeast.values.ValueToParameter;
import popfunc.beast.evolution.populationmodel.StochasticVariableSelection;

import java.util.ArrayList;

public class SVSPopulationFunctionToBEAST implements ValueToBEAST<SVSPopulation, StochasticVariableSelection> {

    @Override
    public StochasticVariableSelection valueToBEAST(Value<SVSPopulation> lphyPopFuncVal, BEASTContext context) {

        StochasticVariableSelection beastPopFunc = new StochasticVariableSelection();

        SVSPopulationFunction gen = (SVSPopulationFunction) lphyPopFuncVal.getGenerator();

        // indicator was already converted to an IntScalarParam by the default IntegerValueToBEAST
        // (registered in context before this converter runs); retrieve that object directly
        // rather than coercing to Real, so the beast-base Input stays Int-typed. The upper bound
        // (models.length - 1) is no longer expressible at construction time here.
        IntScalarParam<?> indicatorParam = (IntScalarParam<?>) context.getBEASTObject(gen.getIndicator());

        Value<PopulationFunction[]> modelsValue = gen.getModels();
        Object[] modelsObjArray = modelsValue.value();

        PopulationFunction[] modelsArray = new PopulationFunction[modelsObjArray.length];
        for (int i = 0; i < modelsArray.length; i++) {
            modelsArray[i] = (PopulationFunction) modelsObjArray[i];
        }

        ArrayList<beast.base.evolution.tree.coalescent.PopulationFunction> modelFuncs = new ArrayList<>(modelsArray.length);

        for (int i = 0; i < modelsArray.length; i++) {
            String modelName = gen.MODELS_PARAM_NAME;
            GraphicalModelNode node = (GraphicalModelNode) (gen.getParams().get(modelName).getInputs().get(0));
            Object contextObj = context.getBEASTObject((Value) node.getInputs().get(i));
            beast.base.evolution.tree.coalescent.PopulationFunction beastPopFunction;
            beastPopFunction = (beast.base.evolution.tree.coalescent.PopulationFunction) contextObj;
            modelFuncs.add(i, beastPopFunction);
        }

        beastPopFunc.setInputValue("indicator", indicatorParam);
        beastPopFunc.setInputValue("models", modelFuncs);
        beastPopFunc.initAndValidate();

        ValueToParameter.setID(beastPopFunc, lphyPopFuncVal);

        return beastPopFunc;
    }

    @Override
    public Class getValueClass() {
        return SVSPopulation.class;
    }

    @Override
    public Class<StochasticVariableSelection> getBEASTClass() {
        return StochasticVariableSelection.class;
    }
}
