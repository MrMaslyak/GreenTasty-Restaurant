package com.restaurantbackendapp.model.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public class GenerateReportRequest {

    @JsonProperty("locationId")
    private String locationId;

    @JsonProperty("startDate")
    private String startDate;

    @JsonProperty("endDate")
    private String endDate;

    @JsonProperty("reportType")
    private String reportType;

    public GenerateReportRequest() {}

    public String getLocationId() { return locationId; }
    public String getStartDate() { return startDate; }
    public String getEndDate() { return endDate; }
    public String getReportType() { return reportType; }
}