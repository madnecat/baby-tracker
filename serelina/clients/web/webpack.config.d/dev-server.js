// Le serveur de développement rend l'app à toutes les adresses, comme le fera celui en ligne : un lien d'e-mail
// (/verify-email#token=…) ouvre donc l'app, qui lit l'adresse elle-même.
if (config.devServer) config.devServer.historyApiFallback = true;
