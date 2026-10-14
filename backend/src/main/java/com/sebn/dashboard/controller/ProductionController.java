package com.sebn.dashboard.controller;

import com.sebn.dashboard.dto.ProductionNeedDTO;
import com.sebn.dashboard.service.ProductionPlanningService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for production planning.
 */
@RestController
@RequestMapping("/api/production")
@RequiredArgsConstructor
public class ProductionController {

    private final ProductionPlanningService productionPlanningService;

    /**
     * Returns immediate production needs for all parts with open orders.
     *
     * <p>Calculation rules documented in ProductionNeedDTO:
     * <ul>
     *   <li>Open orders: status != 50 (Completed)</li>
     *   <li>Backlog: planned - reported (scrapped NOT included)</li>
     *   <li>Latest snapshot: by date, no warehouse aggregation</li>
     *   <li>immediateNeed: max(0, totalBacklog - currentStock)</li>
     *   <li>adjustedNeed: max(immediateNeed, nominalStock - currentStock, 0) if nominalStock defined</li>
     * </ul>
     *
     * @return list of production needs, ordered by adjustedNeed descending
     */
    @GetMapping("/needs")
    public ResponseEntity<List<ProductionNeedDTO>> getImmediateNeeds() {
        List<ProductionNeedDTO> needs = productionPlanningService.calculateImmediateNeeds();
        return ResponseEntity.ok(needs);
    }
}
