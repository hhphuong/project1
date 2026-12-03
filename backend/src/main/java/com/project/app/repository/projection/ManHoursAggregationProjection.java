package com.project.app.repository.projection;

public interface ManHoursAggregationProjection {

    String getPrimaryCode();

    String getPrimaryName();

    String getSecondaryCode();

    String getSecondaryName();

    Long getTotalMinutes();
}

