package com.danielwetan.common.web;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.CommonErrorCode;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class SortFields {

    private SortFields() {
    }

    public static Pageable check(Pageable pageable, Set<String> allowed) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new BusinessException(CommonErrorCode.VALIDATION_FAILED,
                        "sort property '" + order.getProperty() + "' is not sortable; allowed: " + allowed);
            }
        }
        return pageable;
    }
}
