package com.leadu.leadu_backend.domain.study.event;

import com.leadu.leadu_backend.domain.study.service.StudyPlanGenerationService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class StudyPlanGenerationListener {

    private final StudyPlanGenerationService studyPlanGenerationService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRequested(StudyPlanGenerationRequested event) {
        studyPlanGenerationService.processGeneration(event.generationId());
    }
}