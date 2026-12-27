
package com.pkos.backend.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.pkos.backend.config.SearchProperties;
import com.pkos.backend.dto.search.HybridSearchResult;
import com.pkos.backend.entity.Note;
import com.pkos.backend.entity.User;
import com.pkos.backend.repository.NoteRepository;
import com.pkos.backend.service.search.model.SearchCandidate;
import com.pkos.backend.service.search.model.SearchSourceType;
import com.pkos.backend.service.search.SearchServiceImpl;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HybridSearchServiceImpl implements HybridSearchService {

    private final SearchServiceImpl searchServiceImpl;
    private final CurrentUserService currentUserService;
    private final NoteRepository noteRepository;
    private final SearchProperties searchProperties;

    @Override
    public List<HybridSearchResult> search(String query) {

        List<SearchCandidate> rankedCandidates =
                searchServiceImpl.searchCandidates(query);

        List<SearchCandidate> noteCandidates = rankedCandidates.stream()
                .filter(candidate ->
                        candidate.getSourceType() == SearchSourceType.NOTE)
                .limit(searchProperties.getMaxResults())
                .toList();

        if (noteCandidates.isEmpty()) {
            return List.of();
        }

        List<Long> noteIds = noteCandidates.stream()
                .map(SearchCandidate::getId)
                .toList();

        User currentUser = currentUserService.getCurrentUser();

        List<Note> notes =
                noteRepository.findAllByIdInAndUserAndDeletedFalseAndArchivedFalse(
                        noteIds,
                        currentUser
                );

        Map<Long, Note> noteMap = new HashMap<>();

        for (Note note : notes) {
            noteMap.put(note.getId(), note);
        }

        List<HybridSearchResult> results = new ArrayList<>();

        for (SearchCandidate candidate : noteCandidates) {

            Note note = noteMap.get(candidate.getId());

            if (note == null) {
                continue;
            }

            results.add(
                    new HybridSearchResult(
                            note,
                            candidate.getSemanticScore(),
                            candidate.getKeywordScore(),
                            candidate.getFinalScore()
                    )
            );
        }

        return results;
    }
}
