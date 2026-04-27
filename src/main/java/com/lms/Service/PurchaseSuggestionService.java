package com.lms.Service;

import com.lms.Model.Dto.PurchaseSuggestionDTO;

import java.util.List;

public interface PurchaseSuggestionService {
    List<PurchaseSuggestionDTO> getSuggestions();

    List<PurchaseSuggestionDTO> getSuggestionsWithAIReasons();

    byte[] exportSuggestionsExcel();

    String exportSuggestionsCsv();

    byte[] exportSuggestionsWithAIReasonsExcel();

    String exportSuggestionsWithAIReasonsCsv();
}

