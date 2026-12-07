package com.ecommerce.productservice.config;

import org.hibernate.boot.model.FunctionContributions;
import org.hibernate.boot.model.FunctionContributor;
import org.hibernate.type.StandardBasicTypes;

/**
 * Registers match_against(title, description, query) so JPA Criteria queries can use MySQL's
 * FULLTEXT search: MATCH(title, description) AGAINST (query IN BOOLEAN MODE).
 * Loaded through META-INF/services/org.hibernate.boot.model.FunctionContributor.
 */
public class MySqlFunctionsContributor implements FunctionContributor {

    @Override
    public void contributeFunctions(FunctionContributions functions) {
        functions.getFunctionRegistry().registerPattern(
                "match_against",
                "match(?1, ?2) against (?3 in boolean mode)",
                functions.getTypeConfiguration().getBasicTypeRegistry().resolve(StandardBasicTypes.DOUBLE));
    }
}
