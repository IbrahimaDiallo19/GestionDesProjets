/* =========================================================
   LAG Projets — petites interactions communes
   Chaque bloc ne s'active que si les éléments existent sur la page.
   ========================================================= */

document.addEventListener('DOMContentLoaded', () => {

  /* ---------- 1. Afficher / masquer le mot de passe ---------- */
  const toggle = document.getElementById('togglePassword');
  const pwd = document.getElementById('password');
  if (toggle && pwd) {
    toggle.addEventListener('click', () => {
      const visible = pwd.type === 'text';
      pwd.type = visible ? 'password' : 'text';
      toggle.innerHTML = visible ? '<i class="bi bi-eye"></i>' : '<i class="bi bi-eye-slash"></i>';
    });
  }

  /* ---------- 2. Sélecteur « Aperçu du rôle » ---------- */
  const roleSwitch = document.getElementById('roleSwitch');
  if (roleSwitch) {
    const pages = {
      'Gestionnaire': '../gestionnaire/tableau-de-bord.html',
      'Employé': '../employe/mes-taches.html',
      'Administrateur': '../admin/tableau-de-bord.html'
    };
    roleSwitch.addEventListener('change', () => {
      window.location.href = pages[roleSwitch.value];
    });
  }

  /* ---------- 3. Recherche dans un tableau ---------- */
  // <input data-search="#idDuTableau"> filtre les lignes du tableau
  document.querySelectorAll('[data-search]').forEach((input) => {
    const table = document.querySelector(input.dataset.search);
    if (!table) return;
    input.addEventListener('input', () => {
      const query = input.value.toLowerCase().trim();
      table.querySelectorAll('tbody tr').forEach((row) => {
        row.style.display = row.textContent.toLowerCase().includes(query) ? '' : 'none';
      });
    });
  });

  /* ---------- 4. Feuille de temps : calcul automatique des totaux ---------- */
  const sheet = document.querySelector('.timesheet');
  if (sheet) {
    const toNumber = (v) => parseFloat(String(v).replace(',', '.')) || 0;
    const format = (n) => n.toLocaleString('fr-CA', { maximumFractionDigits: 1 }) + ' h';

    const recalc = () => {
      const rows = sheet.querySelectorAll('tbody tr');
      const dayTotals = [0, 0, 0, 0, 0, 0, 0];
      let grand = 0;

      rows.forEach((row) => {
        let rowTotal = 0;
        row.querySelectorAll('.hours').forEach((input, i) => {
          const n = toNumber(input.value);
          rowTotal += n;
          dayTotals[i] += n;
        });
        row.querySelector('.row-total').textContent = format(rowTotal);
        grand += rowTotal;
      });

      sheet.querySelectorAll('tfoot .day-total').forEach((cell, i) => {
        cell.textContent = format(dayTotals[i]);
      });
      sheet.querySelector('tfoot .grand-total').textContent = format(grand);
      document.querySelectorAll('[data-week-total]').forEach((el) => {
        el.textContent = format(grand);
      });
    };

    sheet.addEventListener('input', recalc);
    recalc();
  }

  /* ---------- 5. Liste des feuilles à approuver : sélection ---------- */
  document.querySelectorAll('.sheet-item').forEach((item) => {
    item.addEventListener('click', (e) => {
      e.preventDefault();
      document.querySelectorAll('.sheet-item').forEach((i) => i.classList.remove('active'));
      item.classList.add('active');
    });
  });

  /* ---------- 6. Messages de confirmation (toasts) ---------- */
  // <button data-toast="Texte du message"> affiche un petit message en bas
  const toastEl = document.getElementById('appToast');
  if (toastEl && window.bootstrap) {
    const toast = new bootstrap.Toast(toastEl, { delay: 2500 });
    document.querySelectorAll('[data-toast]').forEach((btn) => {
      btn.addEventListener('click', (e) => {
        if (btn.tagName === 'A' || btn.type === 'submit') e.preventDefault();
        toastEl.querySelector('.toast-body').textContent = btn.dataset.toast;
        toast.show();
      });
    });
  }
});
