package com.pkos.backend.service.search;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.pkos.backend.config.SearchProperties;
import com.pkos.backend.dto.response.SearchResponse;
import com.pkos.backend.dto.response.SearchResult;
import com.pkos.backend.entity.User;
import com.pkos.backend.mapper.SearchMapper;
import com.pkos.backend.service.CurrentUserService;
import com.pkos.backend.service.search.merge.CandidateMergeService;
import com.pkos.backend.service.search.model.SearchCandidate;
import com.pkos.backend.service.search.ranking.HybridRankingService;
import com.pkos.backend.service.search.source.SearchSource;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SearchServiceImpl implements SearchService {

    private final List<SearchSource> searchSources;
    private final CurrentUserService currentUserService;
    private final SearchMapper searchMapper;
    private final HybridRankingService hybridRankingService;
    private final CandidateMergeService candidateMergeService;
    private final SearchProperties searchProperties;

    public List<SearchCandidate> searchCandidates(String query) {

        User currentUser = currentUserService.getCurrentUser();

        List<SearchCandidate> candidates = new ArrayList<>();

        int candidateLimit = searchProperties.getMaxResults();

        for (SearchSource searchSource : searchSources) {
            candidates.addAll(
                    searchSource.search(
                            currentUser,
                            query,
                            0,
                            candidateLimit
                    )
            );
        }

        List<SearchCandidate> mergedCandidates =
                candidateMergeService.merge(candidates);

        return hybridRankingService.rank(mergedCandidates);
    }

    @Override
    public SearchResponse search(
            String query,
            int page,
            int size) {

        List<SearchCandidate> rankedCandidates =
                searchCandidates(query);

        long offset = (long) page * size;

        List<SearchResult> results = rankedCandidates.stream()
                .skip(offset)
                .limit(size)
                .map(searchMapper::fromSearchCandidate)
                .toList();

        return SearchResponse.builder()
                .results(results)
                .totalResults(rankedCandidates.size())
                .build();
    }
}