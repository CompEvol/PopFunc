package popfunc.beast.evolution.populationmodel;

import beast.base.evolution.tree.Tree;
import beast.base.spec.evolution.operator.UpDownOperator;

public interface PopFuncWithUpOp {
    UpDownOperator getUpOperator(Tree tree);
}
