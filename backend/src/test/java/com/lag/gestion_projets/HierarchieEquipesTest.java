package com.lag.gestion_projets;

import static org.junit.jupiter.api.Assertions.*;

import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.service.HierarchieEquipes;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class HierarchieEquipesTest {

  Projet projet(int id) {
    Projet p = new Projet();
    ReflectionTestUtils.setField(p, "idProjet", id);
    return p;
  }

  Equipe equipe(int id, Projet p, Equipe parent) {
    Equipe e = new Equipe();
    ReflectionTestUtils.setField(e, "idEquipe", id);
    e.setProjet(p);
    e.setEquipeParente(parent);
    e.setNom("Équipe " + id);
    return e;
  }

  @Test
  void traiteDixMilleNiveauxSansRecursion() {
    var p = projet(1);
    List<Equipe> liste = new ArrayList<>();
    Equipe parent = null;
    for (int i = 1; i <= 10000; i++) {
      parent = equipe(i, p, parent);
      liste.add(parent);
    }
    var r = HierarchieEquipes.ordonner(liste, 1);
    assertEquals(10000, r.size());
    assertEquals(10000, r.get(9999).niveau());
  }

  @Test
  void refuseCycle() {
    var p = projet(1);
    var a = equipe(1, p, null);
    var b = equipe(2, p, a);
    a.setEquipeParente(b);
    assertThrows(IllegalStateException.class, () ->
      HierarchieEquipes.ordonner(List.of(a, b), 1)
    );
  }

  @Test
  void refuseParentAbsent() {
    var p = projet(1);
    var a = equipe(1, p, null);
    var b = equipe(2, p, a);
    assertThrows(IllegalStateException.class, () ->
      HierarchieEquipes.ordonner(List.of(b), 1)
    );
  }

  @Test
  void refuseAutreProjet() {
    assertThrows(IllegalStateException.class, () ->
      HierarchieEquipes.ordonner(List.of(equipe(1, projet(2), null)), 1)
    );
  }
}
