package popfunc.beast.evolution.populationmodel;

import beast.base.evolution.tree.Tree;
import beast.base.spec.evolution.operator.AdaptableVarianceMultivariateNormalOperator;

public interface PopFuncWithAVMNOp {

    AdaptableVarianceMultivariateNormalOperator getAVMNOperator(Tree tree);
}
