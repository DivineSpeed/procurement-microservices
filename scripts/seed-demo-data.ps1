<#
.SYNOPSIS
  Fills the achat microservices with demo data through the API Gateway (for the demo and the slides).

.DESCRIPTION
  #72: uses only the public API, as the Angular front does (http://localhost:8090/SpringMVC, Keycloak token).
  Creates categories and stocks (two below their minimum), produits assigned to a stock AND a categorie (CQRS commands
  of produit-service), secteurs, fournisseurs with their secteurs, operateurs, then factures with a fournisseur and
  lines: facture-service prices each line from produit-service (Feign), so the amounts are the backend's. Each facture
  gets an operateur; reglements pay all or part of them (from the priced amount); one facture is cancelled.
  Token: client credentials of the confidential client achat-scripts (role admin); its secret is read from the
  repo's .env (KC_SCRIPTS_SECRET) unless -ClientSecret is given. Never printed.
  Skips an application that already has produits, unless -Force (start from scripts\reset-demo-data.ps1, outside
  the repo, for a clean dataset).
  The Rate Limiter of produit-service (5 requests/s per instance) may answer 429: the call is retried after its
  Retry-After.

.EXAMPLE
  .\scripts\seed-demo-data.ps1                                            # local stack (Gateway on 8090)
  .\scripts\seed-demo-data.ps1 -Force                                     # add the demo data next to existing data
  .\scripts\seed-demo-data.ps1 -BaseUrl http://localhost:4200             # through the front's nginx
#>
param(
    [string]$BaseUrl = 'http://localhost:8090',
    [string]$KeycloakUrl = 'http://localhost:8180',
    [string]$ClientSecret = '',
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
$api = "$($BaseUrl.TrimEnd('/'))/SpringMVC"

# ---- Keycloak token (client credentials, role admin) ---------------------------------------------------
if (-not $ClientSecret) {
    $envFile = Join-Path $PSScriptRoot '..\.env'
    if (-not (Test-Path $envFile)) { throw ".env not found ($envFile): pass -ClientSecret" }
    $line = Get-Content $envFile | Where-Object { $_ -match '^\s*KC_SCRIPTS_SECRET=' } | Select-Object -First 1
    if (-not $line) { throw 'KC_SCRIPTS_SECRET missing in .env' }
    $ClientSecret = ($line -replace '^\s*KC_SCRIPTS_SECRET=', '').Trim()
}
$tokenAnswer = Invoke-RestMethod -Method Post -Uri "$($KeycloakUrl.TrimEnd('/'))/realms/achat/protocol/openid-connect/token" `
    -ContentType 'application/x-www-form-urlencoded' `
    -Body @{ grant_type = 'client_credentials'; client_id = 'achat-scripts'; client_secret = $ClientSecret }
$authHeader = @{ Authorization = "Bearer $($tokenAnswer.access_token)" }
Remove-Variable ClientSecret

function Send([string]$Method, [string]$Path, $Body = $null) {
    $params = @{ Method = $Method; Uri = "$api/$Path"; Headers = $authHeader }
    if ($null -ne $Body) {
        # UTF-8 bytes: keeps the accents (Windows PowerShell would otherwise send ISO-8859-1)
        $params.Body = [Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Compress -Depth 5))
        $params.ContentType = 'application/json; charset=utf-8'
    }
    for ($attempt = 1; ; $attempt++) {
        try {
            return Invoke-RestMethod @params
        } catch [System.Net.WebException] {
            $response = $_.Exception.Response
            if ($response -and [int]$response.StatusCode -eq 429 -and $attempt -lt 5) {
                $wait = 1
                if ($response.Headers['Retry-After']) { $wait = [int]$response.Headers['Retry-After'] }
                Start-Sleep -Seconds $wait
                continue
            }
            throw
        }
    }
}

# Windows PowerShell returns a JSON array as one pipeline object (and an empty array as an empty value):
# assign first, then enumerate it explicitly and count real items only
function Count([string]$Path) {
    $items = Send GET $Path
    @(@($items) | Where-Object { $null -ne $_ -and $_ -ne '' }).Count
}

$existing = Count 'produit/retrieve-all-produits'
if ($existing -gt 0 -and -not $Force) {
    Write-Host "The application already has $existing produit(s): nothing done (-Force to add the demo data anyway, or reset-demo-data.ps1 for a clean dataset)."
    exit 0
}
Write-Host "Seeding demo data through $api ..."

# ---- Categories -----------------------------------------------------------------------------------
$categories = @{}
foreach ($c in @(
        @{ key = 'info'; codeCategorie = 'INFO'; libelleCategorie = 'Informatique' },
        @{ key = 'bur';  codeCategorie = 'BUR';  libelleCategorie = 'Bureautique' },
        @{ key = 'mob';  codeCategorie = 'MOB';  libelleCategorie = 'Mobilier' },
        @{ key = 'cons'; codeCategorie = 'CONS'; libelleCategorie = 'Consommables' })) {
    $created = Send POST 'categorieProduit/add-categorieProduit' @{ codeCategorie = $c.codeCategorie; libelleCategorie = $c.libelleCategorie }
    $categories[$c.key] = $created.idCategorieProduit
}

# ---- Stocks (two below their minimum, for the dashboard alerts) ------------------------------------
$stocks = @{}
foreach ($s in @(
        @{ key = 'tunis';   libelleStock = 'Dépôt central Tunis'; qte = 120; qteMin = 30 },
        @{ key = 'sfax';    libelleStock = 'Magasin Sfax';        qte = 45;  qteMin = 20 },
        @{ key = 'sousse';  libelleStock = 'Réserve Sousse';      qte = 8;   qteMin = 15 },
        @{ key = 'bizerte'; libelleStock = 'Entrepôt Bizerte';    qte = 5;   qteMin = 10 })) {
    $created = Send POST 'stock/add-stock' @{ libelleStock = $s.libelleStock; qte = $s.qte; qteMin = $s.qteMin }
    $stocks[$s.key] = $created.idStock
}

# ---- Produits (CQRS commands): created, then assigned to a stock and to a categorie ------------------
$produits = @{}
foreach ($p in @(
        @{ code = 'P-1001'; libelle = 'Ordinateur portable 15"'; prix = 2450.0; stock = 'tunis';   cat = 'info' },
        @{ code = 'P-1002'; libelle = 'Écran 27 pouces';         prix = 890.5;  stock = 'tunis';   cat = 'info' },
        @{ code = 'P-1003'; libelle = 'Clavier mécanique';       prix = 185.0;  stock = 'sfax';    cat = 'info' },
        @{ code = 'P-1004'; libelle = 'Souris sans fil';         prix = 59.9;   stock = 'sfax';    cat = 'info' },
        @{ code = 'P-1005'; libelle = 'Imprimante laser';        prix = 1320.0; stock = 'tunis';   cat = 'bur' },
        @{ code = 'P-1006'; libelle = 'Ramette papier A4';       prix = 14.5;   stock = 'bizerte'; cat = 'cons' },
        @{ code = 'P-1007'; libelle = 'Toner noir';              prix = 210.0;  stock = 'bizerte'; cat = 'cons' },
        @{ code = 'P-1008'; libelle = 'Chaise ergonomique';      prix = 640.0;  stock = 'sousse';  cat = 'mob' },
        @{ code = 'P-1009'; libelle = 'Bureau assis-debout';     prix = 1150.0; stock = 'sousse';  cat = 'mob' })) {
    $created = Send POST 'produit/add-produit' @{ codeProduit = $p.code; libelleProduit = $p.libelle; prix = $p.prix }
    Send PUT "produit/assignProduitToStock/$($created.idProduit)/$($stocks[$p.stock])" | Out-Null
    Send PUT "produit/assignProduitToCategorie/$($created.idProduit)/$($categories[$p.cat])" | Out-Null
    $produits[$p.code] = $created.idProduit
}

# ---- Secteurs d'activite ---------------------------------------------------------------------------
$secteurs = @{}
foreach ($s in @(
        @{ key = 'it';  codeSecteurActivite = 'IT';  libelleSecteurActivite = 'Informatique et télécoms' },
        @{ key = 'ind'; codeSecteurActivite = 'IND'; libelleSecteurActivite = 'Industrie' },
        @{ key = 'srv'; codeSecteurActivite = 'SRV'; libelleSecteurActivite = 'Services' })) {
    $created = Send POST 'secteurActivite/add-secteurActivite' @{ codeSecteurActivite = $s.codeSecteurActivite; libelleSecteurActivite = $s.libelleSecteurActivite }
    $secteurs[$s.key] = $created.idSecteurActivite
}

# ---- Fournisseurs with their secteurs ------------------------------------------------------------------
$fournisseurs = @{}
foreach ($f in @(
        @{ code = 'F-001'; libelle = 'TechnoPlus';  cat = 'CONVENTIONNE'; email = 'contact@technoplus.tn';   adresse = 'Tunis';   mat = '1234567/A/M/000'; sect = @('it') },
        @{ code = 'F-002'; libelle = 'BureauPro';   cat = 'ORDINAIRE';    email = 'ventes@bureaupro.tn';     adresse = 'Sfax';    mat = '2345678/B/M/000'; sect = @('srv') },
        @{ code = 'F-003'; libelle = 'MobiDesign';  cat = 'CONVENTIONNE'; email = 'info@mobidesign.tn';      adresse = 'Sousse';  mat = '3456789/C/M/000'; sect = @('ind') },
        @{ code = 'F-004'; libelle = 'PaperTrade';  cat = 'ORDINAIRE';    email = 'commandes@papertrade.tn'; adresse = 'Bizerte'; mat = '4567890/D/M/000'; sect = @('srv', 'ind') })) {
    $created = Send POST 'fournisseur/add-fournisseur' @{
        code = $f.code; libelle = $f.libelle; categorieFournisseur = $f.cat
        email = $f.email; adresse = $f.adresse; matricule = $f.mat
    }
    foreach ($s in $f.sect) {
        Send PUT "fournisseur/assignSecteurActiviteToFournisseur/$($secteurs[$s])/$($created.idFournisseur)" | Out-Null
    }
    $fournisseurs[$f.code] = $created.idFournisseur
}

# ---- Operateurs ----------------------------------------------------------------------------------------
$operateurs = @()
foreach ($o in @(
        @{ nom = 'Ben Ali';  prenom = 'Sami' },
        @{ nom = 'Trabelsi'; prenom = 'Ines' },
        @{ nom = 'Gharbi';   prenom = 'Youssef' })) {
    $created = Send POST 'operateur/add-operateur' @{ nom = $o.nom; prenom = $o.prenom; password = 'demo-password' }
    $operateurs += $created.idOperateur
}

# ---- Factures: a fournisseur + lines, priced by facture-service through Feign; an operateur each;
#      reglements for all or part of the priced amount; one facture cancelled -------------------------------
$factures = @(
    @{ fournisseur = 'F-001'; op = 0; paid = 1.0; lines = @(@{ p = 'P-1001'; q = 2; r = 5 }, @{ p = 'P-1002'; q = 2; r = 0 }) },
    @{ fournisseur = 'F-002'; op = 1; paid = 0.5; lines = @(@{ p = 'P-1005'; q = 1; r = 0 }, @{ p = 'P-1006'; q = 20; r = 10 }) },
    @{ fournisseur = 'F-003'; op = 2; paid = 0.3; lines = @(@{ p = 'P-1008'; q = 6; r = 10 }, @{ p = 'P-1009'; q = 2; r = 0 }) },
    @{ fournisseur = 'F-004'; op = 1; paid = 0.0; lines = @(@{ p = 'P-1006'; q = 50; r = 0 }, @{ p = 'P-1007'; q = 4; r = 0 }) },
    @{ fournisseur = 'F-001'; op = 0; paid = 1.0; lines = @(@{ p = 'P-1003'; q = 10; r = 0 }, @{ p = 'P-1004'; q = 10; r = 15 }) },
    @{ fournisseur = 'F-002'; op = 2; paid = 0.0; lines = @(@{ p = 'P-1006'; q = 5; r = 0 }); cancel = $true })
$today = (Get-Date).ToString('yyyy-MM-dd')
foreach ($f in $factures) {
    $created = Send POST 'facture/add-facture' @{
        fournisseurId  = $fournisseurs[$f.fournisseur]
        detailsFacture = @($f.lines | ForEach-Object { @{ produitId = $produits[$_.p]; qteCommandee = $_.q; pourcentageRemise = $_.r } })
    }
    if ($created.statut -ne 'VALIDEE') { Write-Warning "facture $($created.idFacture): $($created.statut) ($($created.motifStatut))" }
    Send PUT "facture/assignOperateurToFacture/$($operateurs[$f.op])/$($created.idFacture)" | Out-Null
    if ($f.paid -gt 0) {
        $paye = [math]::Round($created.montantFacture * $f.paid, 3)
        Send POST 'reglement/add-reglement' @{
            montantPaye = $paye; montantRestant = [math]::Round($created.montantFacture - $paye, 3); payee = ($f.paid -ge 1.0)
            dateReglement = $today; factureId = $created.idFacture
        } | Out-Null
    }
    if ($f.cancel) {
        Send PUT "facture/cancel-facture/$($created.idFacture)" | Out-Null
    }
    Write-Host ("  facture #{0} {1}: {2} line(s), {3:N3} DT, {4}" -f $created.idFacture, $f.fournisseur, @($f.lines).Count,
        $created.montantFacture, $(if ($f.cancel) { 'cancelled' } elseif ($f.paid -ge 1.0) { 'paid' } elseif ($f.paid -gt 0) { "paid $([int]($f.paid * 100)) %" } else { 'not paid' }))
}

Write-Host ("Done: {0} categories, {1} stocks, {2} produits, {3} secteurs, {4} fournisseurs, {5} operateurs, {6} factures, {7} reglements." -f
    (Count 'categorieProduit/retrieve-all-categorieProduit'),
    (Count 'stock/retrieve-all-stocks'),
    (Count 'produit/retrieve-all-produits'),
    (Count 'secteurActivite/retrieve-all-secteurActivite'),
    (Count 'fournisseur/retrieve-all-fournisseurs'),
    (Count 'operateur/retrieve-all-operateurs'),
    (Count 'facture/retrieve-all-factures'),
    (Count 'reglement/retrieve-all-reglements'))
