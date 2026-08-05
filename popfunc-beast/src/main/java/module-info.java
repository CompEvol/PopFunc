open module popfunc.beast {
    requires beast.pkgmgmt;
    requires beast.base;
    requires org.apache.commons.math4.legacy;
    requires org.apache.commons.math4.legacy.exception;
    requires java.logging;

    exports popfunc.beast.evolution.populationmodel;

    provides beast.base.core.BEASTInterface with
        popfunc.beast.evolution.populationmodel.Cons_Exp_ConsGrowth,
        popfunc.beast.evolution.populationmodel.ConstantGrowth,
        popfunc.beast.evolution.populationmodel.ExpansionGrowth,
        popfunc.beast.evolution.populationmodel.ExponentialGrowth,
        popfunc.beast.evolution.populationmodel.GompertzGrowth_f0,
        popfunc.beast.evolution.populationmodel.GompertzGrowth_t50,
        popfunc.beast.evolution.populationmodel.LogisticGrowth,
        popfunc.beast.evolution.populationmodel.StochasticVariableSelection;
}
