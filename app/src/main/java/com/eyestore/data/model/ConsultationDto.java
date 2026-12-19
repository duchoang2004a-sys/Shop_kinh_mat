package com.eyestore.data.model;

import java.math.BigDecimal;
import java.util.List;

public class ConsultationDto {
    public Analysis analysis;
    public String reply;
    public List<String> followUpQuestions;
    public List<Recommendation> recommendations;

    public static class Analysis {
        public String type;
        public Double myopiaDiopter;
        public String useCase;
        public String frameWeight;
        public String materialPreference;
        public String frameStylePreference;
        public String colorPreference;
        public BigDecimal budgetMin;
        public BigDecimal budgetMax;
        public boolean needsFollowUp;
        public double confidence;
        public String medicalDisclaimer;
    }

    public static class Recommendation {
        public ProductDto product;
        public int score;
        public String matchReason;
    }
}
