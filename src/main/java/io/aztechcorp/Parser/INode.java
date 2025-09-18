package io.aztechcorp.Parser;

import io.aztechcorp.Context;
import io.aztechcorp.Series;

public interface INode {
    Series eval(Context ctx);
}

