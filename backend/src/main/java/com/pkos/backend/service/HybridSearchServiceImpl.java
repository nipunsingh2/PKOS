package com.pkos.backend.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import com.pkos.backend.config.SearchProperties;
import com.pkos.backend.dto.search.HybridSearchResult;
import com.pkos.backend.entity.Note;
import com.pkos.backend.repository.NoteRepository;
import com.pkos.backend.service.search.merge.CandidateMergeService;
import com.pkos.backend.service.search.model.SearchCandidate;
import com.pkos.backend.service.search.model.SearchSourceType;
import com.pkos.backend.service.search.ranking.HybridRankingService;
import com.pkos.backend.service.search.source.SearchSource;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HybridSearchServiceImpl implements HybridSearchService 
{
        private final List<SearchSource> searchSources;
private final CurrentUserService currentUserService;
private final NoteRepository noteRepository;
private final CandidateMergeService candidateMergeService;
private final HybridRankingService hybridRankingService;
private final SearchProperties searchProperties;

@Override
public List<HybridSearchResult> search(String query) {

    List<SearchCandidate> candidates = new ArrayList<>();

    for (SearchSource searchSource : searchSources) {

        if (searchSource.getSourceType() != SearchSourceType.NOTE) {
            continue;
        }

        candidates.addAll(
                searchSource.search(
                        currentUserService.getCurrentUser(),
                        query,
                        0,
                        searchProperties.getMaxResults()
                )
        );
    }

    List<SearchCandidate> mergedCandidates =
            candidateMergeService.merge(candidates);

    List<SearchCandidate> rankedCandidates =
            hybridRankingService.rank(mergedCandidates);

    List<Long> noteIds = rankedCandidates.stream()
            .map(SearchCandidate::getId)
            .toList();

    if (noteIds.isEmpty()) {
        return List.of();
    }

    List<Note> notes =
            noteRepository.findAllByIdIn(noteIds);

    Map<Long, Note> noteMap = new HashMap<>();

    for (Note note : notes) {
        noteMap.put(note.getId(), note);
    }

    List<HybridSearchResult> results = new ArrayList<>();

    for (SearchCandidate candidate : rankedCandidates) {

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

    return results.stream()
            .limit(searchProperties.getMaxResults())
            .toList();
}
}