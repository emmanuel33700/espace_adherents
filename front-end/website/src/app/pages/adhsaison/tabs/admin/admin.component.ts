import {Router} from '@angular/router';
import {HttpClient} from '@angular/common/http';
import {environment} from '../../../../../environments/environment';
import {Component, HostBinding, OnInit} from '@angular/core';
import {FormBuilder, NgForm} from '@angular/forms';
import {RolesService} from '../../../../../api/generated/authorization/services/roles.service';
import {AuthentificationService} from '../../../../../api/generated/authorization/services/authentification.service';
import {Roles} from '../../../../../api/generated/authorization/models/roles';
import {ActivationAuthentification} from '../../../../../api/generated/authorization/models/activation-authentification';
import {Adherent} from '../../../../../api/generated/adherents/models/adherent';
import {NbToastrService} from '@nebular/theme';
import {LoggerService} from '../../../../@core/utils/logger.service';
import {AdherentService} from '../../../../../api/generated/adherents/services/adherent.service';

@Component({
    selector: 'ngx-tab2',
    styleUrls: ['./admin.component.scss'],
    templateUrl: './admin.component.html',
    standalone: false
})
export class AdminComponent implements OnInit {

  public idAdherent: number = 0;
  adherent: Adherent;
  roles: Roles;
  user: any = {};
  roleStringJzon: string;

  errors: string[] = [];
  messages: string[] = [];
  submitted = false;

  // Toaster
  private index: number = 0;
  @HostBinding('class')
  classes = 'example-items-rows';
  // fin toaster

  // indicateur de chargement
  loading = true;

  // Indicateur de role affecté à l'adhérent
  aRole: boolean = false;

  // statut activiation compte
  compteActive = false;

  confirmation: string | null = null;
  suppressionEnCours = false;

  get suppressionAutorisee(): boolean {
    return localStorage.getItem('ROLE') === 'ADMIN'
      && this.idAdherent > 0 && this.adherent?.id === this.idAdherent
      && Number(localStorage.getItem('id_adh_selected')) === this.idAdherent;
  }

  get texteConfirmation(): string {
    return 'SUPPRIMER ' + this.idAdherent;
  }

  supprimerAdherent(): void {
    if (!this.suppressionAutorisee || this.suppressionEnCours || this.confirmation !== this.texteConfirmation) {
      return;
    }

    this.suppressionEnCours = true;
    this.http.delete(environment.resource_adherents + '/adherent/' + this.idAdherent + '/', {
      responseType: 'text',
    }).subscribe({
      next: () => {
        if (Number(localStorage.getItem('id_adh_selected')) === this.idAdherent) {
          localStorage.removeItem('adh_selected');
          localStorage.removeItem('id_adh_selected');
        }
        this.toastrService.success('Adhérent supprimé');
        this.router.navigateByUrl('/pages/adhsaison/liste', {replaceUrl: true});
      },
      error: (error) => {
        this.loggerService.error(error);
        this.suppressionEnCours = false;
        this.confirmation = '';
        this.toastrService.danger('La suppression de l’adhérent a échoué.');
      },
    });
  }

  constructor(
    private router: Router,
    private http: HttpClient,
    private formBuilder: FormBuilder,
    private rolesService: RolesService,
    private toastrService: NbToastrService,
    private loggerService: LoggerService,
    private authentificationService: AuthentificationService,
    private adherentService: AdherentService,
  ) {
  }

  /**
   *
   */
  ngOnInit(): void {

    this.adherent = JSON.parse(localStorage.getItem('adh_selected'));
    this.idAdherent = Number(localStorage.getItem('id_adh_selected'));

    this.loggerService.info('id adh recupere ' + this.idAdherent);

    // récupéraction du statut (actif / non actif de la conenxion
    this.authentificationService.getAuthentification({idadh: this.idAdherent})
      .subscribe(
        (data) => {
            this.compteActive = data.actif;
        },
        (error) => {
          this.loggerService.error(error);
        },
        () => {


        });

    // récupération du role de la personne
    this.rolesService.getRoles({idadh: this.idAdherent}).subscribe(
      (data) => {
        this.roles = data;
      },
      (error) => {
        this.loggerService.error(error);
      },
      () => {

        if (this.roles.roles == null) {
          this.loggerService.info('Pas de role pour cet utilisateur');
          this.aRole = false;
          this.loading = false;
        } else {
          this.loggerService.info('role recuperer par API ' + JSON.stringify(this.roles));
          this.roleStringJzon = this.getClaims(this.roles);

          if (this.roleStringJzon.includes('ADMIN')) {
            this.user.role = 'ADMIN';
          } else if (this.roleStringJzon.includes('CONSEIL')) {
            this.user.role = 'CONSEIL';
          } else if (this.roleStringJzon.includes('RES_ATELIER')) {
            this.user.role = 'RES_ATELIER';
          }  else {
            this.user.role = 'ADHERENT';
          }
          this.user.email = this.adherent.email;

          this.aRole = true;
          this.loading = false;
        }


      });

  }


  /**
   * Vérifier si la liste est vide
   * @param obj
   */
  private isEmptyUnderkill(obj: any): boolean {
    return Object.keys(obj).length === 0;
  }

  /**
   * @param roles
   */
  getClaims(roles: Roles): string {
    const obj = JSON.parse(JSON.stringify(roles.roles));
    return obj;
  }

  /**
   * Changer de role
   * @param form
   */
  submit(form: NgForm) {

    // Initialisation des variables
    this.submitted = true;
    this.errors = [];
    this.messages = [];


    this.loggerService.info('role saisie ' + this.user.role);
    if (this.user.role === 'ADMIN') {
      this.roles.roles = ['ADMIN', 'CONSEIL', 'ADHERENT', 'RES_ATELIER'];
    } else if (this.user.role === 'CONSEIL') {
      this.roles.roles = ['CONSEIL', 'ADHERENT', 'RES_ATELIER'];
    } else if (this.user.role === 'RES_ATELIER') {
      this.roles.roles = ['ADHERENT', 'RES_ATELIER'];
    } else {
      this.roles.roles = ['ADHERENT'];
    }
    this.roles.login = this.adherent.email;

    this.rolesService.updateRoles({idadh: this.idAdherent, body: this.roles})
      .subscribe(
        (data) => {
          this.loggerService.info(JSON.stringify(data));
        },
        (error) => {
          this.loggerService.error(error);
          this.toastrService.danger(
            'Erreur technique lors de enregistrement',
            'Erreur ');
          this.submitted = false;
        },
        () => {
          this.loggerService.info('MàJ OK');
          this.toastrService.success(
            'Mise à jour finalisée',
            'Opération réussie');
          this.submitted = false;
        },
      );
  }

  /**
   * Charger statut de l'activiation du compte
   * @param $event
   */
  chargerStatutAuthentification(event: any) {
    let activation: ActivationAuthentification;
    activation = {};
    if (event.target.checked) {
      activation.statutActivation = true;
    } else {
      activation.statutActivation = false;
    }

    this.authentificationService.activationAuthentification({idadh: this.idAdherent, body: activation})
      .subscribe(
        (data) => {
          this.loggerService.info(JSON.stringify(data));
        },
        (error) => {
          this.loggerService.error(error);
          this.toastrService.danger(
            'Erreur technique lors de enregistrement',
            'Erreur ');
          this.submitted = false;
        },
        () => {
          this.loggerService.info('MàJ OK');
          this.toastrService.success(
            'Mise à jour finalisée',
            'Opération réussie');
          this.submitted = false;
        },
      );
  }

  /**
   * Demander l'envoi d'un nouveau mail pour la pré inscription
   */
  demanderEnvoiNailPreInscription() {

    this.adherentService.activerCompteAdherent({idadh: this.idAdherent})
      .subscribe(
        (data) => {
          this.loggerService.info(JSON.stringify(data));
        },
        (error) => {
          this.loggerService.error(error);
          this.toastrService.danger(
            'Erreur technique lors de enregistrement',
            'Erreur ');
          this.submitted = false;
        },
        () => {
          this.loggerService.info('MàJ OK');
          this.toastrService.success(
            'Mail envoyé',
            'Opération réussie');
          this.submitted = false;
        },
      );

  }
}
