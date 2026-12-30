const carsRoot = document.querySelector('#cars');
const rentalsRoot = document.querySelector('#rentals');
const carSelect = document.querySelector('#rental-car');
const carForm = document.querySelector('#car-form');
const rentalForm = document.querySelector('#rental-form');

async function api(path, options = {}) {
  const response = await fetch(path, { ...options, headers: { 'Content-Type': 'application/json', ...(options.headers || {}) } });
  if (!response.ok) {
    let message = `Erreur ${response.status}`;
    try { message = (await response.json()).error || message; } catch { /* empty response */ }
    throw new Error(message);
  }
  return response.status === 204 ? null : response.json();
}

function formatPrice(value) {
  return new Intl.NumberFormat('fr-MA', { maximumFractionDigits: 2 }).format(value);
}

function showMessage(element, message, isError = false) {
  element.textContent = message;
  element.classList.toggle('error', isError);
}

function makeElement(tag, className, text) {
  const element = document.createElement(tag);
  if (className) element.className = className;
  if (text !== undefined) element.textContent = text;
  return element;
}

function renderCars(cars) {
  carsRoot.replaceChildren();
  document.querySelector('#car-count').textContent = cars.length;
  carSelect.replaceChildren(new Option(cars.length ? 'Choisir une voiture' : 'Ajoutez une voiture d’abord', ''));
  cars.forEach((car) => {
    const card = makeElement('article', 'car-card');
    const top = makeElement('div', 'car-top');
    top.append(makeElement('span', 'car-icon', '↗'), makeElement('span', 'badge', car.available ? 'Disponible' : 'Indisponible'));
    const title = makeElement('h3', '', `${car.brand} ${car.model}`);
    const registration = makeElement('p', 'registration', car.registration);
    const bottom = makeElement('div', 'car-bottom');
    const price = makeElement('strong', 'price', formatPrice(car.dailyRate));
    price.append(makeElement('small', '', ' DH / jour'));
    bottom.append(price, makeElement('span', 'registration', `Véhicule #${car.id}`));
    card.append(top, title, registration, bottom);
    carsRoot.append(card);
    carSelect.add(new Option(`${car.brand} ${car.model} · ${formatPrice(car.dailyRate)} DH/jour`, car.id));
  });
  if (!cars.length) carsRoot.append(makeElement('div', 'empty-card', 'Votre flotte est vide. Ajoutez votre première voiture pour commencer.'));
}

function renderRentals(rentals) {
  rentalsRoot.replaceChildren();
  document.querySelector('#rental-count').textContent = rentals.length;
  if (!rentals.length) {
    rentalsRoot.append(makeElement('div', 'empty-card', 'Aucune réservation pour le moment.'));
    return;
  }
  rentals.forEach((rental) => {
    const row = makeElement('article', 'rental-item');
    const main = makeElement('div', 'rental-main');
    main.append(makeElement('strong', '', `${rental.car.brand} ${rental.car.model}`), makeElement('span', '', `${rental.customerName} · ${rental.car.registration}`));
    const dates = makeElement('span', 'rental-detail', `${rental.startDate} → ${rental.endDate}`);
    const status = makeElement('span', `rental-status${rental.status === 'CANCELLED' ? ' cancelled' : ''}`, rental.status === 'ACTIVE' ? 'Confirmée' : 'Annulée');
    row.append(main, dates, status);
    if (rental.status === 'ACTIVE') {
      const cancel = makeElement('button', 'cancel-button', 'Annuler');
      cancel.type = 'button';
      cancel.addEventListener('click', async () => {
        try { await api(`/api/rentals/${rental.id}/cancel`, { method: 'POST' }); await refresh(); }
        catch (error) { showMessage(document.querySelector('#rental-message'), error.message, true); }
      });
      row.append(cancel);
    }
    rentalsRoot.append(row);
  });
}

async function refresh() {
  try {
    const [cars, rentals] = await Promise.all([api('/api/cars'), api('/api/rentals')]);
    renderCars(cars);
    renderRentals(rentals);
  } catch (error) {
    carsRoot.replaceChildren(makeElement('div', 'empty-card', `Impossible de charger les données : ${error.message}`));
  }
}

document.querySelector('#show-car-form').addEventListener('click', () => {
  carForm.classList.remove('hidden');
  carForm.querySelector('[name="brand"]').focus();
});
document.querySelector('#hide-car-form').addEventListener('click', () => carForm.classList.add('hidden'));

carForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  const data = new FormData(carForm);
  const payload = { brand: data.get('brand').trim(), model: data.get('model').trim(), registration: data.get('registration').trim(), dailyRate: Number(data.get('dailyRate')) };
  const message = document.querySelector('#car-message');
  try {
    await api('/api/cars', { method: 'POST', body: JSON.stringify(payload) });
    carForm.reset();
    showMessage(message, 'Voiture ajoutée à la flotte.');
    await refresh();
  } catch (error) { showMessage(message, error.message, true); }
});

rentalForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  const data = new FormData(rentalForm);
  const payload = { carId: Number(data.get('carId')), customerName: data.get('customerName').trim(), startDate: data.get('startDate'), endDate: data.get('endDate') };
  const message = document.querySelector('#rental-message');
  try {
    await api('/api/rentals', { method: 'POST', body: JSON.stringify(payload) });
    rentalForm.reset();
    setDefaultDates();
    showMessage(message, 'Réservation créée avec succès.');
    await refresh();
  } catch (error) { showMessage(message, error.message, true); }
});

function setDefaultDates() {
  const start = new Date();
  start.setDate(start.getDate() + 1);
  const end = new Date(start);
  end.setDate(end.getDate() + 2);
  document.querySelector('#start-date').value = start.toLocaleDateString('sv-SE');
  document.querySelector('#end-date').value = end.toLocaleDateString('sv-SE');
}

setDefaultDates();
refresh().catch((error) => {
  showMessage(carsRoot, `Impossible de charger les données : ${error.message}`, true);
});
