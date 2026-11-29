package com.senac.viajaapi;

import java.time.LocalTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@RestController
@RequestMapping("/trip-locals")
@Tag(name = "trip-locals", description = "Paradas de roteiro: listagem paginada, consulta por viagem e por id, criacao, atualizacao e exclusao.")
public class TripLocalController {

    private final TripLocalRepository repository;
    private final TripRepository tripRepository;
    private final TripAccess tripAccess;
    private final TripMemoRepository memos;
    private final LocalRepository localRepository;
    private final TripLocalModelAssembler assembler;
    private final org.springframework.data.web.PagedResourcesAssembler<TripLocal> pagedResourcesAssembler;

    public TripLocalController(TripLocalRepository repository, TripRepository tripRepository, TripAccess tripAccess, TripMemoRepository memos, LocalRepository localRepository, TripLocalModelAssembler assembler,
            org.springframework.data.web.PagedResourcesAssembler<TripLocal> pagedResourcesAssembler) {
        this.repository = repository;
        this.memos = memos;
        this.tripRepository = tripRepository;
        this.tripAccess = tripAccess;
        this.localRepository = localRepository;
        this.assembler = assembler;
        this.pagedResourcesAssembler = pagedResourcesAssembler;
    }

    @Operation(summary = "Listar paradas de roteiro", description = "Retorna lista paginada de todas as paradas de roteiro cadastradas.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista paginada de paradas com links HATEOAS")
    @GetMapping
    public ResponseEntity<PagedModel<EntityModel<TripLocal>>> getAllTripLocals(
            @org.springdoc.core.annotations.ParameterObject @PageableDefault(size = 10, page = 0, sort = "id") Pageable pageable) {
        List<Long> tripIds = tripRepository.findByUserId(tripAccess.currentUserId(), Pageable.unpaged()).stream().map(Trip::getId).toList();
        Page<TripLocal> page = repository.findById_TripIdIn(tripIds, pageable);
        PagedModel<EntityModel<TripLocal>> pagedModel = pagedResourcesAssembler.toModel(page, assembler);
        return ResponseEntity.ok(pagedModel);
    }

    @Operation(summary = "Listar paradas por viagem", description = "Retorna todas as paradas de uma viagem, ordenadas por dia e ordem.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de paradas da viagem")
    @GetMapping("/trip/{tripId}")
    public List<TripLocal> getTripLocalsByTrip(@Parameter(description = "Identificador numerico da viagem") @PathVariable Long tripId) {
        tripAccess.requireOwner(tripId);
        return repository.findById_TripIdOrderByDayAscOrderIndexAsc(tripId);
    }

    @Operation(summary = "Criar parada de roteiro")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Parada criada com sucesso")
    @PostMapping
    @Transactional
    public ResponseEntity<EntityModel<TripLocal>> newTripLocal(@RequestBody @Valid TripLocal newTripLocal) {
        Trip trip = tripAccess.requireOwnerForUpdate(newTripLocal.getTripId());
        if (newTripLocal.getLocalId() == null) throw new IllegalArgumentException("Place is required");
        Local place = localRepository.findById(newTripLocal.getLocalId()).orElseThrow(() -> new IllegalArgumentException("Place does not exist"));
        if (!java.util.Objects.equals(trip.getCityId(), place.getCityId())) throw new IllegalArgumentException("Place must belong to the trip city");
        validate(newTripLocal);
        validatePosition(newTripLocal, trip);
        if (repository.existsById(newTripLocal.getId())) throw new IllegalArgumentException("Place already belongs to the itinerary");
        newTripLocal.setCreatedAt(java.time.LocalDateTime.now());
        TripLocal saved = repository.save(newTripLocal);
        EntityModel<TripLocal> entityModel = assembler.toModel(saved);
        return ResponseEntity.created(entityModel.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(entityModel);
    }

    @Operation(summary = "Buscar parada por id", description = "Identificadores compostos: tripId e localId.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Parada encontrada")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Parada nao encontrada")
    @GetMapping("/{tripId}/{localId}")
    public EntityModel<TripLocal> getTripLocalById(
            @Parameter(description = "Identificador numerico da viagem") @PathVariable Long tripId,
            @Parameter(description = "Identificador numerico do local") @PathVariable Long localId) {
        tripAccess.requireOwner(tripId);
        TripLocal tripLocal = repository.findById(new TripLocalId(tripId, localId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parada nao encontrada com tripId: " + tripId + " e localId: " + localId));
        return assembler.toModel(tripLocal);
    }

    @Operation(summary = "Atualizar parada")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Parada atualizada com sucesso")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Parada nao encontrada")
    @PutMapping("/{tripId}/{localId}")
    @Transactional
    public ResponseEntity<EntityModel<TripLocal>> updateTripLocal(
            @Parameter(description = "Identificador numerico da viagem") @PathVariable Long tripId,
            @Parameter(description = "Identificador numerico do local") @PathVariable Long localId,
            @RequestBody @Valid TripLocal newTripLocal) {
        Trip trip = tripAccess.requireOwnerForUpdate(tripId);
        TripLocal tripLocal = repository.findById(new TripLocalId(tripId, localId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parada nao encontrada com tripId: " + tripId + " e localId: " + localId));
        validate(newTripLocal);
        newTripLocal.setTripId(tripId);
        newTripLocal.setLocalId(localId);
        validatePosition(newTripLocal, trip);
        tripLocal.setOrderIndex(newTripLocal.getOrderIndex());
        tripLocal.setDay(newTripLocal.getDay());
        tripLocal.setNote(newTripLocal.getNote());
        return ResponseEntity.ok(assembler.toModel(repository.save(tripLocal)));
    }

    @Operation(summary = "Atualizar horário e conclusão da parada")
    @PutMapping("/{tripId}/{localId}/schedule")
    @Transactional
    public EntityModel<TripLocal> updateSchedule(@PathVariable Long tripId, @PathVariable Long localId,
            @Valid @RequestBody StopSchedule request) {
        tripAccess.requireOwnerForUpdate(tripId);
        TripLocal stop = repository.findById(new TripLocalId(tripId, localId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Stop does not exist"));
        stop.setScheduledTime(request.scheduledTime() == null ? null : LocalTime.parse(request.scheduledTime()));
        stop.setCompleted(request.completed());
        return assembler.toModel(stop);
    }

    public record StopSchedule(
            @Pattern(regexp = "(?:[01][0-9]|2[0-3]):[0-5][0-9]") String scheduledTime,
            @NotNull Boolean completed) {
    }

    @Operation(summary = "Excluir parada")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Parada excluída com sucesso")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Parada nao encontrada")
    @DeleteMapping("/{tripId}/{localId}")
    @Transactional
    public ResponseEntity<?> deleteTripLocal(
            @Parameter(description = "Identificador numerico da viagem") @PathVariable Long tripId,
            @Parameter(description = "Identificador numerico do local") @PathVariable Long localId) {
        tripAccess.requireOwnerForUpdate(tripId);
        if (!repository.existsById(new TripLocalId(tripId, localId))) {
            return ResponseEntity.notFound().build();
        }
        memos.deleteAll(memos.findByTripIdAndLocalId(tripId, localId));
        memos.flush();
        repository.deleteById(new TripLocalId(tripId, localId));
        return ResponseEntity.noContent().build();
    }

    private void validatePosition(TripLocal stop, Trip trip) {
        if (trip.getStartDate() != null && trip.getEndDate() != null && stop.getDay() >
                java.time.temporal.ChronoUnit.DAYS.between(trip.getStartDate(), trip.getEndDate()) + 1) {
            throw new IllegalArgumentException("Day exceeds trip dates");
        }
        boolean collision = repository.findById_TripIdOrderByDayAscOrderIndexAsc(trip.getId()).stream().anyMatch(existing ->
                !existing.getLocalId().equals(stop.getLocalId()) && existing.getDay().equals(stop.getDay()) && existing.getOrderIndex().equals(stop.getOrderIndex()));
        if (collision) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "Order already used");
    }

    private void validate(TripLocal stop) {
        if (stop.getDay() == null || stop.getDay() < 1 || stop.getOrderIndex() == null || stop.getOrderIndex() < 1) {
            throw new IllegalArgumentException("Day and order must be positive");
        }
    }
}
