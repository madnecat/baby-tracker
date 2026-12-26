// La page de secours des liens d'e-mail et d'invitation : l'app n'est pas installée, ou une messagerie a ouvert le lien
// dans son propre navigateur (docs/v1/emails.md, « Les liens d'app »). Le jeton reste dans le navigateur : cette page
// n'envoie rien à personne.
"use strict";

const TEXTS = {
  fr: {
    "verify-email": ["Confirmer l’adresse", "Ce lien termine la création du compte dans l’app Serelina."],
    "reset-password": ["Nouveau mot de passe", "Ce lien sert à choisir un nouveau mot de passe dans l’app Serelina."],
    "forgot-password": ["Mot de passe oublié", "L’app Serelina peut envoyer un lien pour choisir un nouveau mot de passe."],
    "invitation": ["Invitation", "Ce lien sert à rejoindre un foyer dans l’app Serelina."],
    home: ["Serelina", "Tout noter d’une main, tout comprendre d’un coup d’œil."],
    unknown: ["Page introuvable", "Cette adresse ne mène nulle part."],
    incomplete: "Ce lien est incomplet. L’ouvrir à nouveau depuis le message reçu.",
    open: "Ouvrir dans l’app",
    copy: "Copier le lien",
    copied: "Lien copié",
    help: "L’app ne s’ouvre pas ? L’installer d’abord. Sinon, copier le lien, puis le coller dans Serelina : « Une invitation ? » sur l’écran de bienvenue.",
    computer: "À ouvrir sur le téléphone où Serelina est installée.",
  },
  en: {
    "verify-email": ["Confirm your address", "This link finishes creating your account in the Serelina app."],
    "reset-password": ["New password", "This link lets you choose a new password in the Serelina app."],
    "forgot-password": ["Forgot password", "The Serelina app can send you a link to choose a new password."],
    "invitation": ["Invitation", "This link lets you join a household in the Serelina app."],
    home: ["Serelina", "Log everything one-handed, understand it all at a glance."],
    unknown: ["Page not found", "This address leads nowhere."],
    incomplete: "This link is incomplete. Open it again from the message you received.",
    open: "Open in the app",
    copy: "Copy the link",
    copied: "Link copied",
    help: "The app doesn’t open? Install it first. Otherwise, copy the link and paste it in Serelina, under “Got an invitation?” on the welcome screen.",
    computer: "Open it on the phone where Serelina is installed.",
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
  element(id).hidden = false;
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
  for (const id of ["open", "copy", "address", "help"]) element(id).hidden = true;
  if (!known || page === "home" || page === "unknown") return;

  const token = location.hash.match(/^#token=[A-Za-z0-9_-]+$/)?.[0];
  if (page !== "forgot-password" && !token) return show("text", texts.incomplete);

  const fragment = token ?? "";
  const link = `${location.origin}/${page}${fragment}`;
  if (isPhoneOrTablet()) {
    show("open", texts.open);
    element("open").href = appAddress(page, fragment);
    show("help", texts.help);
  } else {
    show("help", texts.computer);
  }
  show("copy", texts.copy);
  element("copy").onclick = async () => {
    try {
      await navigator.clipboard.writeText(link);
      show("copy", texts.copied);
    } catch {
      // Le navigateur d'une messagerie refuse souvent la copie : le lien s'affiche, déjà sélectionné.
      element("address").hidden = false;
      element("address").value = link;
      element("address").select();
    }
  };
}

render();
// Un autre lien ouvert dans le même onglet ne change que ce qui suit le # : la page ne se recharge pas.
addEventListener("hashchange", render);
