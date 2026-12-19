package com.eyestore.consultation;

import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;

@Component
public class OpticalAttributeExtractor {
    public OpticalAttributes extract(String normalized) {
        String material = null;
        if (normalized.contains("titan") || normalized.contains("titanium")) material = "Titanium";
        else if (normalized.contains("nhua") || normalized.contains("acetate")) material = "Nhựa";
        else if (normalized.contains("kim loai")) material = "Kim loại";

        String frameStyle = null;
        if (normalized.contains("mat tron") || normalized.contains("khuon mat tron")) {
            frameStyle = "Vuông";
        } else if (normalized.contains("gong tron") || normalized.contains("kinh tron")) {
            frameStyle = "Tròn";
        } else if (normalized.contains("gong vuong") || normalized.contains("kinh vuong")) {
            frameStyle = "Vuông";
        } else if (normalized.contains("oval")) {
            frameStyle = "Oval";
        } else if (normalized.contains("aviator") || normalized.contains("phi cong")) {
            frameStyle = "Aviator";
        }

        String color = null;
        if (normalized.contains("mau den") || normalized.contains("gong den") || normalized.contains("den")) color = "Đen";
        else if (normalized.contains("mau bac") || normalized.contains("xam")) color = "Xám";
        else if (normalized.contains("vang")) color = "Vàng";
        else if (normalized.contains("nau") || normalized.contains("doi moi")) color = "Nâu";

        String weight = (normalized.contains("nhe") || normalized.contains("khong nang")) ? "lightweight" : null;

        List<String> features = new ArrayList<>();
        if (normalized.contains("chong tray")) features.add("Chống trầy");
        if (normalized.contains("uv") || normalized.contains("tia cuc tim")) features.add("UV");
        if (normalized.contains("ben")) features.add("Bền");
        if (normalized.contains("giam gia") || normalized.contains("khuyen mai")) features.add("ON_SALE");

        return new OpticalAttributes(material, frameStyle, color, weight, features);
    }

    public record OpticalAttributes(
            String materialPreference,
            String frameStylePreference,
            String colorPreference,
            String frameWeight,
            List<String> featureNeeds
    ) {}
}
