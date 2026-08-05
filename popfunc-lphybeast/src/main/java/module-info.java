open module popfunc.lphybeast {
    requires lphy.beast;
    requires beast.base;
    requires popfunc.beast;
    requires lphy.base;

    exports popfunc.lphybeast.spi;
    exports popfunc.lphybeast.tobeast.generators;
    exports popfunc.lphybeast.tobeast.values;

    provides lphybeast.spi.LPhyBEASTMapping with popfunc.lphybeast.spi.LBPopfunc;
}
