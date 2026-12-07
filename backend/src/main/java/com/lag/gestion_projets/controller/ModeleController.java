package com.lag.gestion_projets.controller;

import java.net.URI;
import java.util.*;
import jakarta.validation.Valid;
import com.lag.gestion_projets.dto.*;
import com.lag.gestion_projets.service.ModeleService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/modeles")
public class ModeleController {
    private final ModeleService service;
    public ModeleController(ModeleService service) { this.service=service; }
    @GetMapping public List<ModeleDto.Resume> lister(Authentication auth) { return service.lister(auth); }
    @GetMapping("/{id}") public ModeleDto.Detail consulter(@PathVariable Integer id,Authentication auth) { return service.consulter(id,auth); }
    @PostMapping public ResponseEntity<ModeleDto.Detail> creer(@Valid @RequestBody ModeleDto.Creation demande,Authentication auth) {
        var modele=service.creer(demande,auth);
        return ResponseEntity.created(URI.create("/api/modeles/"+modele.modele().idModele())).body(modele);
    }
    @PostMapping("/{id}/projets") public ResponseEntity<ProjetDto.Reponse> dupliquer(@PathVariable Integer id,
            @RequestBody ProjetDto.Enregistrement demande,Authentication auth) {
        var projet=service.dupliquer(id,demande,auth);
        return ResponseEntity.created(URI.create("/api/projets/"+projet.idProjet())).body(projet);
    }
    @DeleteMapping("/{id}") public ResponseEntity<Void> supprimer(@PathVariable Integer id,
            @Valid @RequestBody ModeleDto.Suppression demande,Authentication auth) {
        service.supprimer(id,demande,auth); return ResponseEntity.noContent().build();
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,String>> metier(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message",e.getReason()==null?"Opération refusée.":e.getReason()));
    }
    @ExceptionHandler({MethodArgumentNotValidException.class,HttpMessageNotReadableException.class})
    public ResponseEntity<Map<String,String>> donnees(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("message","Vérifiez les champs obligatoires, les nombres, les dates et le nom de confirmation."));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String,String>> conflit(DataIntegrityViolationException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message","Opération annulée : des données liées ou un conflit d'enregistrement empêchent sa réalisation. Actualisez avant de réessayer."));
    }
}
