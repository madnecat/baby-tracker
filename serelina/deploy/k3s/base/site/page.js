// La page de secours des liens d'e-mail et d'invitation : l'app n'est pas installée, ou une messagerie a ouvert le lien
// dans son propre navigateur (docs/v1/emails.md, « Les liens d'app »). Le jeton reste dans le navigateur : cette page
// n'envoie rien à personne.
"use strict";

const TEXTS = {
  fr: {
    "verify-email": ["Confirmer l’adresse", "Pour terminer la création du compte dans l’app Serelina."],
    "reset-password": ["Nouveau mot de passe", "À choisir dans l’app Serelina."],
    "forgot-password": ["Mot de passe oublié", "L’app Serelina envoie un lien pour en choisir un nouveau."],
    "invitation": ["Invitation", "Pour rejoindre un foyer dans l’app Serelina."],
    home: ["Serelina", "Tout noter d’une main, tout comprendre d’un coup d’œil."],
    unknown: ["Page introuvable", ""],
    incomplete: "Ce lien est incomplet. L’ouvrir à nouveau depuis le message reçu.",
    open: "Ouvrir dans l’app",
    help: "Si l’app ne s’ouvre pas : l’installer, puis rouvrir ce lien.",
    computer: "Ouvrir ce lien sur le téléphone où Serelina est installée.",
  },
  en: {
    "verify-email": ["Confirm your address", "To finish creating your account in the Serelina app."],
    "reset-password": ["New password", "Choose it in the Serelina app."],
    "forgot-password": ["Forgot password", "The Serelina app sends you a link to choose a new one."],
    "invitation": ["Invitation", "To join a household in the Serelina app."],
    home: ["Serelina", "Log everything one-handed, understand it all at a glance."],
    unknown: ["Page not found", ""],
    incomplete: "This link is incomplete. Open it again from the message you received.",
    open: "Open in the app",
    help: "If the app doesn’t open: install it, then open this link again.",
    computer: "Open this link on the phone where Serelina is installed.",
  },
};

/** L'adresse qui ouvre l'app. Un lien https vers ce même site resterait dans le navigateur : c'est la règle de Safari. */
function appAddress(page, fragment) {
  // Android : l'identifiant de l'app dans l'adresse, pour qu'aucune autre app ne puisse recevoir le jeton.
  if (/Android/.test(navigator.userAgent)) {
    return `intent://${location.host}/${page}${fragment}#Intent;scheme=https;package=fr.candelaresi.serelina;end`;
  }
  return `serelina://open/${page}${fragment}`;
}

function isPhoneOrTablet() {
  // Un iPad se présente comme un Mac, mais un Mac n'a pas d'écran tactile.
  return /Android|iPhone|iPad/.test(navigator.userAgent) || (/Macintosh/.test(navigator.userAgent) && navigator.maxTouchPoints > 1);
}

const element = (id) => document.getElementById(id);

function show(id, text) {
  element(id).textContent = text;
  element(id).hidden = !text;
}

function render() {
  const language = navigator.language.toLowerCase().startsWith("fr") ? "fr" : "en";
  const texts = TEXTS[language];
  const page = location.pathname.slice(1) || "home";
  const known = Object.hasOwn(TEXTS.fr, page) && Array.isArray(texts[page]);
  const [title, text] = texts[known ? page : "unknown"];
  document.documentElement.lang = language;
  document.title = title === "Serelina" ? title : `${title} · Serelina`;
  show("title", title);
  show("text", text);
  for (const id of ["open", "help"]) element(id).hidden = true;
  if (!known || page === "home" || page === "unknown") return;

  const token = location.hash.match(/^#token=[A-Za-z0-9_-]+$/)?.[0];
  if (page !== "forgot-password" && !token) return show("text", texts.incomplete);
  // En attendant l'app web, où ces liens se termineront (P-27).
  if (!isPhoneOrTablet()) return show("text", texts.computer);
  show("open", texts.open);
  element("open").href = appAddress(page, token ?? "");
  show("help", texts.help);
}

render();
// Un autre lien ouvert dans le même onglet ne change que ce qui suit le # : la page ne se recharge pas.
addEventListener("hashchange", render);
