import {Injectable} from '@angular/core';
import {NbToastrService} from '@nebular/theme';
import {LoggerService} from '../../@core/utils';
import {DocumentationService} from '../../../api/generated/utilitaire/services/documentation.service';

@Injectable({providedIn: 'root'})
export class TelechargementDocumentService {
  constructor(private documentationService: DocumentationService,
              private loggerService: LoggerService,
              private toastrService: NbToastrService) {}

  telechargerFichier(document: {id: number, lienFichier: string, nom: string}): void {
    this.documentationService.getFichier$Response({idFichier: document.id}).subscribe({
      next: (response) => {
        const fichier = response.body;
        if (!(fichier instanceof Blob)) {
          this.toastrService.danger('La réponse du serveur ne contient pas de fichier binaire', 'Erreur');
          return;
        }
        const disposition = response.headers.get('Content-Disposition') || '';
        const nomEncode = /filename\*\s*=\s*UTF-8'[^']*'([^;]+)/i.exec(disposition);
        const nomSimple = /filename\s*=\s*(?:"((?:\\.|[^"\\])*)"|([^;]+))/i.exec(disposition);
        let nomFichier = nomSimple ? (nomSimple[1] || nomSimple[2]).trim() : '';
        if (nomEncode) {
          try {
            nomFichier = decodeURIComponent(nomEncode[1].trim());
          } catch {
            // Conserver le nom simple si le nom encodé est invalide.
          }
        }
        const url = URL.createObjectURL(fichier);
        const lien = window.document.createElement('a');
        lien.href = url;
        lien.download = (nomFichier || document.lienFichier || document.nom).split(/[\\/]/).pop();
        window.document.body.appendChild(lien);
        lien.click();
        lien.remove();
        setTimeout(() => URL.revokeObjectURL(url), 60000);
      },
      error: (error) => {
        this.loggerService.error(error);
        this.toastrService.danger(
          'Erreur lors du téléchargement du document',
          'Erreur');
      },
    });
  }
}
