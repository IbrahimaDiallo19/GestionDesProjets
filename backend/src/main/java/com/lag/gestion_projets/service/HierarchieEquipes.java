package com.lag.gestion_projets.service;

import com.lag.gestion_projets.entity.Equipe;
import java.util.*;

public final class HierarchieEquipes {

  private HierarchieEquipes() {}

  public record Noeud(Equipe equipe, int niveau) {}

  public static List<Noeud> ordonner(List<Equipe> equipes, Integer projet) {
    Map<Integer, Equipe> index = new LinkedHashMap<>();
    Map<Integer, List<Equipe>> enfants = new HashMap<>();
    List<Equipe> racines = new ArrayList<>();
    for (Equipe e : equipes)
      if (
        e.getIdEquipe() == null ||
        !Objects.equals(projet, e.getProjet().getIdProjet()) ||
        index.put(e.getIdEquipe(), e) != null
      ) throw incoherence();
    for (Equipe e : equipes) {
      if (e.getEquipeParente() == null) racines.add(e);
      else {
        Integer p = e.getEquipeParente().getIdEquipe();
        if (!index.containsKey(p)) throw incoherence();
        enfants.computeIfAbsent(p, k -> new ArrayList<>()).add(e);
      }
    }
    Deque<Noeud> pile = new ArrayDeque<>();
    for (int i = racines.size() - 1; i >= 0; i--) pile.push(
      new Noeud(racines.get(i), 1)
    );
    List<Noeud> resultat = new ArrayList<>();
    while (!pile.isEmpty()) {
      Noeud n = pile.pop();
      resultat.add(n);
      List<Equipe> suite = enfants.getOrDefault(
        n.equipe().getIdEquipe(),
        List.of()
      );
      for (int i = suite.size() - 1; i >= 0; i--) pile.push(
        new Noeud(suite.get(i), n.niveau() + 1)
      );
    }
    if (resultat.size() != equipes.size()) throw incoherence();
    return resultat;
  }

  private static IllegalStateException incoherence() {
    return new IllegalStateException(
      "La hiérarchie des équipes est incohérente. Vérifiez les liens entre les groupes du projet."
    );
  }
}
