/*
 * GovCat - GovWay API Catalogue
 * https://github.com/link-it/govcat
 *
 * Copyright (c) 2021-2026 Link.it srl (https://link.it).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 3, as published by
 * the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package org.govway.catalogo;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.stream.Collectors;

import javax.naming.NamingException;
import httpauth.ClientCredentialsTokenStore;
import httpauth.OutboundAuthRegistry;
import httpauth.OutboundAuthentication;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import javax.sql.DataSource;

import org.apache.tika.Tika;
import org.govway.catalogo.audit.AuditModificheInterceptor;
import org.govway.catalogo.assembler.AdesioneDettaglioAssembler;
import org.govway.catalogo.assembler.AdesioneEngineAssembler;
import org.govway.catalogo.assembler.AdesioneItemAssembler;
import org.govway.catalogo.assembler.AllegatoApiAssembler;
import org.govway.catalogo.assembler.AllegatoServizioAssembler;
import org.govway.catalogo.assembler.ApiDettaglioAssembler;
import org.govway.catalogo.assembler.ApiEngineAssembler;
import org.govway.catalogo.assembler.ApiItemAssembler;
import org.govway.catalogo.assembler.CategoriaDettaglioAssembler;
import org.govway.catalogo.assembler.CategoriaEngineAssembler;
import org.govway.catalogo.assembler.CategoriaItemAssembler;
import org.govway.catalogo.assembler.CategoriaServizioItemAssembler;
import org.govway.catalogo.assembler.ClasseUtenteDettaglioAssembler;
import org.govway.catalogo.assembler.ClasseUtenteItemAssembler;
import org.govway.catalogo.assembler.ClientAdesioneItemAssembler;
import org.govway.catalogo.assembler.ClientDettaglioAssembler;
import org.govway.catalogo.assembler.ClientEngineAssembler;
import org.govway.catalogo.assembler.ClientItemAssembler;
import org.govway.catalogo.assembler.CoreEngineAssembler;
import org.govway.catalogo.assembler.DocumentoAllegatoAssembler;
import org.govway.catalogo.assembler.DocumentoAssembler;
import org.govway.catalogo.assembler.DominioDettaglioAssembler;
import org.govway.catalogo.assembler.DominioEngineAssembler;
import org.govway.catalogo.assembler.DominioItemAssembler;
import org.govway.catalogo.assembler.ErogazioneItemAssembler;
import org.govway.catalogo.assembler.GruppoDettaglioAssembler;
import org.govway.catalogo.assembler.GruppoEngineAssembler;
import org.govway.catalogo.assembler.GruppoItemAssembler;
import org.govway.catalogo.assembler.HttpBasicEstensioneClientAssembler;
import org.govway.catalogo.assembler.HttpsEstensioneClientAssembler;
import org.govway.catalogo.assembler.HttpsPdndEstensioneClientAssembler;
import org.govway.catalogo.assembler.HttpsPdndSignEstensioneClientAssembler;
import org.govway.catalogo.assembler.HttpsSignEstensioneClientAssembler;
import org.govway.catalogo.assembler.IndirizzoIpEstensioneClientAssembler;
import org.govway.catalogo.assembler.ItemMessaggioAdesioneAssembler;
import org.govway.catalogo.assembler.ItemMessaggioServizioAssembler;
import org.govway.catalogo.assembler.NoDatiEstensioneClientAssembler;
import org.govway.catalogo.assembler.NotificaDettaglioAssembler;
import org.govway.catalogo.assembler.NotificaEngineAssembler;
import org.govway.catalogo.assembler.NotificaItemAssembler;
import org.govway.catalogo.assembler.OAuthAuthorizationCodeEstensioneClientAssembler;
import org.govway.catalogo.assembler.OAuthClientCredentialsEstensioneClientAssembler;
import org.govway.catalogo.assembler.OrganizzazioneDettaglioAssembler;
import org.govway.catalogo.assembler.OrganizzazioneItemAssembler;
import org.govway.catalogo.assembler.PdndEstensioneClientAssembler;
import org.govway.catalogo.assembler.ProfiloAssembler;
import org.govway.catalogo.assembler.ReferenteAdesioneAssembler;
import org.govway.catalogo.assembler.ReferenteDominioAssembler;
import org.govway.catalogo.assembler.ReferenteServizioAssembler;
import org.govway.catalogo.assembler.ServizioDettaglioAssembler;
import org.govway.catalogo.assembler.ServizioEngineAssembler;
import org.govway.catalogo.assembler.ServizioGruppoItemAssembler;
import org.govway.catalogo.assembler.ServizioItemAssembler;
import org.govway.catalogo.assembler.SignEstensioneClientAssembler;
import org.govway.catalogo.assembler.SignPdndEstensioneClientAssembler;
import org.govway.catalogo.assembler.SoggettoDettaglioAssembler;
import org.govway.catalogo.assembler.SoggettoItemAssembler;
import org.govway.catalogo.assembler.TassonomiaDettaglioAssembler;
import org.govway.catalogo.assembler.TassonomiaItemAssembler;
import org.govway.catalogo.assembler.UtenteDettaglioAssembler;
import org.govway.catalogo.assembler.UtenteEngineAssembler;
import org.govway.catalogo.assembler.UtenteItemAssembler;
import org.govway.catalogo.authorization.AdesioneAuthorization;
import org.govway.catalogo.authorization.ClasseUtenteAuthorization;
import org.govway.catalogo.authorization.ClientAuthorization;
import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.authorization.DominioAuthorization;
import org.govway.catalogo.authorization.GruppoAuthorization;
import org.govway.catalogo.authorization.OrganizzazioneAuthorization;
import org.govway.catalogo.authorization.PackageAuthorization;
import org.govway.catalogo.authorization.ServizioAuthorization;
import org.govway.catalogo.authorization.SoggettoAuthorization;
import org.govway.catalogo.authorization.UtenteAuthorization;
import org.govway.catalogo.cache.CacheConfiguration;
import org.govway.catalogo.cache.CatalogoCache;
import org.govway.catalogo.cache.GovwayCache;
import org.govway.catalogo.controllers.csv.AdesioneCsvBuilder;
import org.govway.catalogo.controllers.csv.ServizioBuilder;
import org.govway.catalogo.core.business.utils.ConfigurazioneEService;
import org.govway.catalogo.core.business.utils.EServiceBuilder;
import org.govway.catalogo.core.business.utils.NotificheUtils;
import org.govway.catalogo.core.business.utils.SchedaAdesioneBuilder;
import org.govway.catalogo.core.business.utils.StampeLabels;
import org.govway.catalogo.core.business.utils.UrlInvocazioneConfigurata;
import org.govway.catalogo.core.business.utils.UrlInvocazioneProfiloDominio;
import org.govway.catalogo.core.business.utils.YamltoJsonUtils;
import org.govway.catalogo.core.orm.entity.OrganizzazioneEntity;
import org.govway.catalogo.monitoraggioutils.FiltriUtils;
import org.govway.catalogo.monitoraggioutils.IMonitoraggioClient;
import org.govway.catalogo.monitoraggioutils.IStatisticheClient;
import org.govway.catalogo.oidc.TokenApiDelegate;
import org.govway.catalogo.monitoraggioutils.allarmi.AllarmiClient;
import org.govway.catalogo.monitoraggioutils.transazioni.TransazioneBuilder;
import org.govway.catalogo.pdnd.controllers.PDNDClientFactory;
import org.govway.catalogo.services.RateLimitingRegole;
import org.govway.catalogo.servlets.model.AnalisiContenutiAuditEnum;
import org.govway.catalogo.servlets.model.ConfigurazioneAudit;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.ConfigurazioneProfilo;
import org.govway.catalogo.servlets.model.ConfigurazioneProfiloDominio;
import org.govway.catalogo.servlets.model.ConfigurazioneStepWizard;
import org.govway.catalogo.servlets.model.ConfigurazioneUrlInvocazioneAmbiente;
import org.govway.catalogo.servlets.model.ConfigurazioneStepWizardSezione;
import org.govway.catalogo.servlets.pdnd.client.api.impl.ApiClient;
import org.hibernate.cfg.AvailableSettings;
import org.openapitools.jackson.nullable.JsonNullableModule;
import org.hibernate.jpa.SpecHints;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.annotation.PropertySources;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jndi.JndiTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.util.FileCopyUtils;

import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;


@SpringBootApplication
@ComponentScan(basePackages = {"org.govway.catalogo.core.orm.entity","org.govway.catalogo.controllers","org.govway.catalogo", "org.govway.catalogo.core.services", "org.openapitools.configuration"})
@EnableJpaRepositories(entityManagerFactoryRef = "entityManagerFactory",
transactionManagerRef = "transactionManager",
basePackages = {"org.govway.catalogo.core.dao.repositories"})
@EnableTransactionManagement
@PropertySources({
    @PropertySource("classpath:govcat-api.properties"),
    @PropertySource(value = "file:${org.govway.api.catalogo.resource.path:/var/govcat/conf/govcat-api.properties}", ignoreResourceNotFound = true),
    @PropertySource(value = "classpath:govcat-stampe.properties", encoding = "UTF-8"),
    @PropertySource(value = "file:${org.govway.api.catalogo.stampe.path:/var/govcat/conf/govcat-stampe.properties}", ignoreResourceNotFound = true, encoding = "UTF-8")
})
public class OpenAPI2SpringBoot extends SpringBootServletInitializer {

	private static final Logger logger = LoggerFactory.getLogger(OpenAPI2SpringBoot.class);

	/** Vecchio nome della chiave degli stati negli step del wizard, oggi {@code stati}. */
	private static final String CHIAVE_STATI_WIZARD_DEPRECATA = "\"stati_adesione\"";

    @Value("${spring.datasource.jndi-name}")
	String jndiName;
	
    @Bean
    public DataSource dataSource() throws NamingException {
		DataSource lookup = (DataSource) new JndiTemplate().lookup(this.jndiName);
		return lookup;
    }

    @Bean
    @ConfigurationProperties(prefix="spring.jpa.properties")
    public Properties jpaProperties() {
    	return new Properties();
    }
    
    @Bean(name ="transactionManager") 
	public JpaTransactionManager jpaTransactionManager(EntityManagerFactory entityManagerFactory) {
		JpaTransactionManager transactionManager = new JpaTransactionManager();
		transactionManager.setEntityManagerFactory(entityManagerFactory);
		transactionManager.setRollbackOnCommitFailure(true);
		return transactionManager;		  
	}

	/**
	 * Timeout di default delle query JPA in secondi (Issue 500): alla scadenza il driver annulla la
	 * query sul database, che altrimenti continuerebbe a girare anche dopo l'abbandono del client.
	 * Vale per la singola query, non per la transazione. 0 disattiva il limite.
	 */
	@Value("${db.query.timeout_secondi:300}")
	int queryTimeoutSecondi;

	/**
	 * Imposta il timeout di default delle query ({@code jakarta.persistence.query.timeout}, in
	 * millisecondi), salvo che sia gia` configurato esplicitamente tra le {@code spring.jpa.properties}.
	 */
	static void applicaQueryTimeout(Properties jpaProperties, int timeoutSecondi) {
		if(timeoutSecondi > 0) {
			jpaProperties.putIfAbsent(SpecHints.HINT_SPEC_QUERY_TIMEOUT, timeoutSecondi * 1000);
		}
	}

	@Bean(name ="entityManagerFactory") 
	public LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) throws NamingException {

		LocalContainerEntityManagerFactoryBean entityManagerFactoryBean = new LocalContainerEntityManagerFactoryBean();

//		entityManagerFactoryBean.setDataSource(dataSource());
		entityManagerFactoryBean.setDataSource(dataSource);
		HibernateJpaVendorAdapter hibernateJpaVendorAdapter = new HibernateJpaVendorAdapter();
		hibernateJpaVendorAdapter.setGenerateDdl(false);
		entityManagerFactoryBean.setJpaVendorAdapter(hibernateJpaVendorAdapter);
		entityManagerFactoryBean.setPackagesToScan(OrganizzazioneEntity.class.getPackage().getName());
		
		Properties jpaProperties = jpaProperties();
		applicaQueryTimeout(jpaProperties, this.queryTimeoutSecondi);
		// Registro di audit (Issue 411): modifiche al database della richiesta per la modalita` diff
		// dell'analisi dei contenuti; senza una richiesta tracciata in modalita` diff non fa nulla
		jpaProperties.putIfAbsent(AvailableSettings.INTERCEPTOR, new AuditModificheInterceptor());
		entityManagerFactoryBean.setJpaProperties(jpaProperties);

		return entityManagerFactoryBean;
	}

    @Value("${monitor.client_class}")
	String monitorClientClass;
    
    @Value("${statistiche.client_class}")
	String statisticheClientClass;
    
	@Bean(name ="monitorClientClass") 
	public IMonitoraggioClient monitorClientClass() throws Exception {
		Object obj = Class.forName(this.monitorClientClass).getDeclaredConstructor().newInstance();

		if(obj instanceof IMonitoraggioClient) {
			return (IMonitoraggioClient) obj;
		} else {
			throw new Exception("Classe ["+this.monitorClientClass+"] non implementa l'interfaccia [" + IMonitoraggioClient.class + "]");
		}
	}

	@Bean(name ="statisticheClientClass")
	public IStatisticheClient statisticheClientClass() throws Exception {
		Object obj = Class.forName(this.statisticheClientClass).getDeclaredConstructor().newInstance();

		if(obj instanceof IStatisticheClient) {
			return (IStatisticheClient) obj;
		} else {
			throw new Exception("Classe ["+this.statisticheClientClass+"] non implementa l'interfaccia [" + IStatisticheClient.class + "]");
		}
	}

	@Value("${org.govway.api.catalogo.configurazione.path:/var/govcat/conf/configurazione.json}")
	String configurazioneJsonPath;

	@Value("${api.mode:full}")
	String apiMode;

	/**
	 * Mapper con cui si legge il {@code configurazione.json}, con i moduli di retrocompatibilita`
	 * dei formati precedenti del file.
	 */
	public static ObjectMapper configurazioneObjectMapper() {
		ObjectMapper om = new ObjectMapper();
		om.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
		om.registerModule(stepWizardStatiAliasModule());
		om.registerModule(ProfiloDominioStringaDeserializer.module());
		return om;
	}

	@Bean(name ="configurazione")
	public Configurazione configurazione(IMonitoraggioClient monitoraggioClient) throws IOException {
		Resource resource = new FileSystemResource(this.configurazioneJsonPath);
		InputStream inputStream = resource.getInputStream();
		byte[] fileData = FileCopyUtils.copyToByteArray(inputStream);
		String outputString = new String(fileData);
		ObjectMapper om = configurazioneObjectMapper();

		if(outputString.contains(CHIAVE_STATI_WIZARD_DEPRECATA)) {
			logger.warn("Il file di configurazione [{}] usa la chiave deprecata 'stati_adesione' negli step del wizard: "
					+ "rinominarla in 'stati'. La chiave e' ancora accettata in lettura ma il supporto verra' rimosso.",
					this.configurazioneJsonPath);
		}

		Configurazione configurazione = om.readValue(outputString, Configurazione.class);

		// La versione delle API PDND e' letta anche dalla console, attraverso l'API di configurazione,
		// per decidere quali funzionalita' mostrare: se il file non la indica si espone comunque il
		// default effettivo, altrimenti l'integrazione userebbe la v3 mentre la console, che considera
		// il campo assente equivalente alla v1, continuerebbe a nascondere le funzionalita' disponibili.
		if(configurazione.getGenerale() != null && configurazione.getGenerale().getPdndVersion() == null) {
			configurazione.getGenerale().setPdndVersion(PDNDClientFactory.VERSIONE_DEFAULT);
		}

		// Analisi dei contenuti del registro di audit: anche la console la legge, per decidere se
		// mostrare i contenuti delle operazioni; se il file non la indica vale disabled
		if(configurazione.getAudit() == null) {
			configurazione.setAudit(new ConfigurazioneAudit());
		}
		if(configurazione.getAudit().getAnalisiContenuti() == null) {
			configurazione.getAudit().setAnalisiContenuti(AnalisiContenutiAuditEnum.DISABLED);
		}

		// La regola del rate limiting e` letta anche dalla console: ai profili che non la dichiarano
		// si assegna il default effettivo, come per la versione delle API PDND
		RateLimitingRegole.applicaDefault(configurazione);

		configurazione.getMonitoraggio().setLimitata(monitoraggioClient.isLimitata());
		if (configurazione.getMonitoraggio() != null) {
			configurazione.getMonitoraggio().setLimitata(monitoraggioClient.isLimitata());
		}

		return configurazione;
	}

	@Bean(name ="oidcTokenApiDelegate")
	@ConditionalOnMissingBean(TokenApiDelegate.class)
	public TokenApiDelegate oidcTokenApiDelegate() {
		// Nessuna implementazione configurata: usa l'implementazione di default che lancia eccezioni
		return new org.govway.catalogo.oidc.DefaultTokenApiImpl();
	}

	@Bean
	public NotificheUtils notificheUtils() {
		return new NotificheUtils();
	}

	@Bean
	public TransazioneBuilder transazioneBuilder() {
		return new TransazioneBuilder();
	}
	
	@Value("${monitor.catalogo.cache.enabled}")
	private boolean catalogoCacheEnable;
	
	@Value("${monitor.catalogo.cache.ttl}")
	private long catalogoCacheTtl;

	@Value("${monitor.catalogo.cache.maxElements}")
	private Integer catalogoCacheMaxElements;

	@Bean
	public CatalogoCache catalogoCache() {
		CacheConfiguration cacheConfiguration = new CacheConfiguration();
		cacheConfiguration.setEnabled(this.catalogoCacheEnable);
		cacheConfiguration.setTtl(this.catalogoCacheTtl);
		cacheConfiguration.setMaxElements(this.catalogoCacheMaxElements);
		return new CatalogoCache(cacheConfiguration);
	}
	
	@Value("${monitor.govway.cache.enabled}")
	private boolean govwayCacheEnable;
	
	@Value("${monitor.govway.cache.ttl}")
	private long govwayCacheTtl;

	@Value("${monitor.govway.cache.maxElements}")
	private Integer govwayCacheMaxElements;

	@Bean
	public GovwayCache govwayCache() {
		CacheConfiguration cacheConfiguration = new CacheConfiguration();
		cacheConfiguration.setEnabled(this.govwayCacheEnable);
		cacheConfiguration.setTtl(this.govwayCacheTtl);
		cacheConfiguration.setMaxElements(this.govwayCacheMaxElements);
		return new GovwayCache(cacheConfiguration);
	}
	
    @Bean
    public FiltriUtils filtriUtils() {
    	return new FiltriUtils();
    }

    @Bean
    public ServizioBuilder servizioBuilder() {
    	return new ServizioBuilder();
    }

    @Bean
    public AdesioneCsvBuilder adesioneCsvBuilder() {
    	return new AdesioneCsvBuilder();
    }

    @Bean
    public ProfiloAssembler profiloAssembler() {
    	return new ProfiloAssembler();
    }
    
    @Bean
    public AllarmiClient allarmiClient() {
    	return new AllarmiClient();
    }
    
    @Bean
    public Tika tika() {
    	return new Tika();
    }
    
    @Bean
    public CategoriaEngineAssembler categoriaEngineAssembler() {
    	return new CategoriaEngineAssembler();
    }
    
    @Bean
    public CategoriaServizioItemAssembler categoriaServizioItemAssembler() {
    	return new CategoriaServizioItemAssembler();
    }
    
    @Bean
    public NotificaItemAssembler notificaItemAssembler() {
    	return new NotificaItemAssembler();
    }
    
    @Bean
    public NotificaDettaglioAssembler notificaDettaglioAssembler() {
    	return new NotificaDettaglioAssembler();
    }
    
    @Bean
    public NotificaEngineAssembler notificaCoreAssembler() {
    	return new NotificaEngineAssembler();
    }
    
    @Bean
    public OrganizzazioneItemAssembler organizzazioneItemAssembler() {
    	return new OrganizzazioneItemAssembler();
    }
    
    @Bean
    public OrganizzazioneDettaglioAssembler organizzazioneDettaglioAssembler() {
    	return new OrganizzazioneDettaglioAssembler();
    }
    
    @Bean
    public SoggettoItemAssembler soggettoItemAssembler() {
    	return new SoggettoItemAssembler();
    }
    
    @Bean
    public SoggettoDettaglioAssembler soggettoDettaglioAssembler() {
    	return new SoggettoDettaglioAssembler();
    }
    
    @Bean
    public ClasseUtenteItemAssembler classeutenteItemAssembler() {
    	return new ClasseUtenteItemAssembler();
    }
    
    @Bean
    public ClasseUtenteDettaglioAssembler classeutenteDettaglioAssembler() {
    	return new ClasseUtenteDettaglioAssembler();
    }

    @Bean
    public UtenteItemAssembler utenteItemAssembler() {
    	return new UtenteItemAssembler();
    }
    
    @Bean
    public UtenteEngineAssembler utenteEngineAssembler() {
    	return new UtenteEngineAssembler();
    }
    
    @Bean
    public UtenteDettaglioAssembler utenteDettaglioAssembler() {
    	return new UtenteDettaglioAssembler();
    }

    @Bean
    public GruppoItemAssembler gruppoItemAssembler() {
    	return new GruppoItemAssembler();
    }
    
    @Bean
    public GruppoDettaglioAssembler gruppoDettaglioAssembler() {
    	return new GruppoDettaglioAssembler();
    }

    @Bean
    public GruppoEngineAssembler gruppoEngineAssembler() {
    	return new GruppoEngineAssembler();
    }

    @Bean
    public DominioItemAssembler dominioItemAssembler() {
    	return new DominioItemAssembler();
    }
    
    @Bean
    public DominioDettaglioAssembler dominioDettaglioAssembler() {
    	return new DominioDettaglioAssembler();
    }

    @Bean
    public DominioEngineAssembler dominioEngineAssembler() {
    	return new DominioEngineAssembler();
    }

    @Bean
    public ServizioItemAssembler servizioItemAssembler() {
    	return new ServizioItemAssembler();
    }
    
    @Bean
    public ServizioGruppoItemAssembler servizioGruppoItemAssembler() {
    	return new ServizioGruppoItemAssembler();
    }
    
    @Bean
    public ServizioDettaglioAssembler servizioDettaglioAssembler() {
    	return new ServizioDettaglioAssembler();
    }

    @Bean
    public ServizioEngineAssembler servizioEngineAssembler() {
    	return new ServizioEngineAssembler();
    }

    @Bean
    public ApiEngineAssembler apiEngineAssembler() {
    	return new ApiEngineAssembler();
    }

    @Bean
    public CoreEngineAssembler coreEngineAssembler() {
    	return new CoreEngineAssembler();
    }

    @Bean
    public ClientEngineAssembler clientEngineAssembler() {
    	return new ClientEngineAssembler();
    }

    @Bean
    public ApiItemAssembler apiItemAssembler() {
    	return new ApiItemAssembler();
    }
    
    @Bean
    public ApiDettaglioAssembler apiDettaglioAssembler() {
    	return new ApiDettaglioAssembler();
    }

    @Bean
    public AdesioneItemAssembler adesioneItemAssembler() {
    	return new AdesioneItemAssembler();
    }
    
    @Bean
    public AdesioneDettaglioAssembler adesioneDettaglioAssembler() {
    	return new AdesioneDettaglioAssembler();
    }

    @Bean
    public AdesioneEngineAssembler adesioneEngineAssembler() {
    	return new AdesioneEngineAssembler();
    }

    @Bean
    public TassonomiaItemAssembler tassonomiaItemAssembler() {
    	return new TassonomiaItemAssembler();
    }
    
    @Bean
    public TassonomiaDettaglioAssembler tassonomiaDettaglioAssembler() {
    	return new TassonomiaDettaglioAssembler();
    }

    @Bean
    public CategoriaItemAssembler categoriaItemAssembler() {
    	return new CategoriaItemAssembler();
    }
    
    @Bean
    public CategoriaDettaglioAssembler categoriaDettaglioAssembler() {
    	return new CategoriaDettaglioAssembler();
    }

    @Bean
    public ItemMessaggioServizioAssembler itemMessaggioAssembler() {
    	return new ItemMessaggioServizioAssembler();
    }

    @Bean
    public DocumentoAllegatoAssembler documentoAllegatoAssembler() {
    	return new DocumentoAllegatoAssembler();
    }

    @Bean
    public DocumentoAssembler documentoAssembler() {
    	return new DocumentoAssembler();
    }

    @Bean
    public AllegatoServizioAssembler allegatoServizioAssembler() {
    	return new AllegatoServizioAssembler();
    }

    @Bean
    public ClientDettaglioAssembler clientDettaglioAssembler() {
    	return new ClientDettaglioAssembler();
    }

    @Bean
    public ClientItemAssembler clientItemAssembler() {
    	return new ClientItemAssembler();
    }

    @Bean
    public ClientAdesioneItemAssembler clientAdesioneItemAssembler() {
    	return new ClientAdesioneItemAssembler();
    }

    @Bean
    public ItemMessaggioAdesioneAssembler itemMessaggioAdesioneAssembler() {
    	return new ItemMessaggioAdesioneAssembler();
    }

    @Bean
    public ErogazioneItemAssembler erogazioneItemAssembler() {
    	return new ErogazioneItemAssembler();
    }

    // RequestUtils bean rimosso - gestito automaticamente da Spring tramite @Component/@ConditionalOnProperty
    // Le implementazioni sono:
    // - HeaderRequestUtils (modalità HEADER, default)
    // - OidcRequestUtils (modalità OIDC_JWT)

    @Bean
    public AllegatoApiAssembler allegatoApiAssembler() {
    	return new AllegatoApiAssembler();
    }

    @Bean
    public ReferenteServizioAssembler referenteServizioAssembler() {
    	return new ReferenteServizioAssembler();
    }

    @Bean
    public ReferenteAdesioneAssembler referenteAdesioneAssembler() {
    	return new ReferenteAdesioneAssembler();
    }

    @Bean
    public ReferenteDominioAssembler referenteDominioAssembler() {
    	return new ReferenteDominioAssembler();
    }
    
    @Bean
    public HttpsEstensioneClientAssembler httpsEstensioneClientAssembler(){
    	return new HttpsEstensioneClientAssembler();
    }
    @Bean
    public HttpsPdndEstensioneClientAssembler httpsPdndEstensioneClientAssembler(){
    	return new HttpsPdndEstensioneClientAssembler();
    }
    @Bean
    public PdndEstensioneClientAssembler pdndEstensioneClientAssembler(){
    	return new PdndEstensioneClientAssembler();
    }
    @Bean
    public HttpsPdndSignEstensioneClientAssembler httpsPdndSignEstensioneClientAssembler(){
    	return new HttpsPdndSignEstensioneClientAssembler();
    }
    @Bean
    public SignPdndEstensioneClientAssembler signPdndEstensioneClientAssembler(){
    	return new SignPdndEstensioneClientAssembler();
    }
    @Bean
    public HttpsSignEstensioneClientAssembler httpsSignEstensioneClientAssembler(){
    	return new HttpsSignEstensioneClientAssembler();
    }
    @Bean
    public SignEstensioneClientAssembler signEstensioneClientAssembler(){
    	return new SignEstensioneClientAssembler();
    }
    @Bean
    public IndirizzoIpEstensioneClientAssembler indirizzoIpEstensioneClientAssembler(){
    	return new IndirizzoIpEstensioneClientAssembler();
    }
    @Bean
    public NoDatiEstensioneClientAssembler noDatiEstensioneClientAssembler(){
    	return new NoDatiEstensioneClientAssembler();
    }
    @Bean
    public OAuthAuthorizationCodeEstensioneClientAssembler oauthAuthorizationCodeEstensioneClientAssembler(){
    	return new OAuthAuthorizationCodeEstensioneClientAssembler();
    }
    @Bean
    public OAuthClientCredentialsEstensioneClientAssembler oauthClientCredentialsEstensioneClientAssembler(){
    	return new OAuthClientCredentialsEstensioneClientAssembler();
    }
    @Bean
    public HttpBasicEstensioneClientAssembler httpBasicEstensioneClientAssembler(){
    	return new HttpBasicEstensioneClientAssembler();
    }

    @Bean
    public ClientAuthorization ClientAuthorization() {
    	return new ClientAuthorization();
    }
    
    @Bean
    public ClasseUtenteAuthorization ClasseUtenteAuthorization() {
    	return new ClasseUtenteAuthorization();
    }
    
    @Bean
    public CoreAuthorization CoreAuthorization() {
    	return new CoreAuthorization();
    }
    

    @Bean
    public DominioAuthorization DominioAuthorization() {
    	return new DominioAuthorization();
    }
    

    @Bean
    public GruppoAuthorization GruppoAuthorization() {
    	return new GruppoAuthorization();
    }
    
    @Bean
    public OrganizzazioneAuthorization OrganizzazioneAuthorization() {
    	return new OrganizzazioneAuthorization();
    }
    

    @Bean
    public ServizioAuthorization ServizioAuthorization() {
    	return new ServizioAuthorization();
    }
    
    @Bean
    public PackageAuthorization PackageAuthorization() {
    	return new PackageAuthorization();
    }
    
    @Bean
    public AdesioneAuthorization AdesioneAuthorization() {
    	return new AdesioneAuthorization();
    }
    

    @Bean
    public SoggettoAuthorization SoggettoAuthorization() {
    	return new SoggettoAuthorization();
    }
    

    @Bean
    public UtenteAuthorization UtenteAuthorization() {
    	return new UtenteAuthorization();
    }

    @Bean
    public EServiceBuilder eServiceBuilder() {
        return new EServiceBuilder();
    }

    @Bean
    public SchedaAdesioneBuilder schedaAdesioneBuilder() {
        return new SchedaAdesioneBuilder();
    }

    /**
     * Configurazione delle etichette per i PDF.
     * Le properties vengono lette automaticamente dal file govcat-stampe.properties
     * con il prefisso "stampe." (es. stampe.eservice.titolo, stampe.scheda.header).
     * Spring Boot fa il binding automatico sui setter di StampeLabels.
     */
    @Bean
    @ConfigurationProperties(prefix = "stampe")
    public StampeLabels stampeLabels() {
        return new StampeLabels();
    }

    @Value("${openapi.yaml.max_aliases_for_collections:500}")
    int yamlMaxAliasesForCollections;

    @Value("${openapi.yaml.nesting_depth_limit:50}")
    int yamlNestingDepthLimit;

    @PostConstruct
    public void configureYamlParserLimits() {
        YamltoJsonUtils.setMaxAliasesForCollections(this.yamlMaxAliasesForCollections);
        YamltoJsonUtils.setNestingDepthLimit(this.yamlNestingDepthLimit);
    }

    @Value("${pdf.logo}")
	String pdfLogoResource;
    
    @Value("${template.url_invocazione}")
	String templateUrlInvocazione;
    
    @Value("${baseurl.collaudo}")
	String baseUrlCollaudo;
    
    @Value("${baseurl.produzione}")
	String baseUrlProduzione;

    private static List<UrlInvocazioneConfigurata> toUrlInvocazioneConfigurate(List<ConfigurazioneUrlInvocazioneAmbiente> configurate) {
        return Optional.ofNullable(configurate).orElse(Collections.emptyList()).stream()
                .map(u -> new UrlInvocazioneConfigurata(u.getIdentificativo(), u.getEtichetta(), u.getUrlPrefix(), u.getTemplateUrl()))
                .collect(Collectors.toList());
    }

    /**
     * Voci dei domini di ciascun profilo, nell'ordine della configurazione e compresi i profili
     * senza domini. Una voce senza nome di dominio, o due voci con lo stesso dominio e lo stesso
     * intermediato ma URL diverse, rendono ambigua la URL predefinita: l'avvio viene interrotto.
     * Le voci ripetute identiche (anche nel vecchio formato a soli nomi) sono tollerate.
     */
    public static Map<String, List<UrlInvocazioneProfiloDominio>> toUrlInvocazioneProfili(List<ConfigurazioneProfilo> profili) {
        Map<String, List<UrlInvocazioneProfiloDominio>> map = new LinkedHashMap<>();

        for(ConfigurazioneProfilo p: Optional.ofNullable(profili).orElse(Collections.emptyList())) {
            List<UrlInvocazioneProfiloDominio> voci = new ArrayList<>();

            for(ConfigurazioneProfiloDominio d: Optional.ofNullable(p.getDomini()).orElse(Collections.emptyList())) {
                if(d.getDominio() == null || d.getDominio().isBlank()) {
                    throw new IllegalStateException("Profilo [" + p.getCodiceInterno() + "]: voce di domini senza nome del dominio");
                }

                UrlInvocazioneProfiloDominio voce = new UrlInvocazioneProfiloDominio(d.getDominio(), d.isIntermediato(),
                        d.getUrlInvocazione(), d.getUrlPrefixCollaudo(), d.getUrlPrefixProduzione());

                Optional<UrlInvocazioneProfiloDominio> stessaChiave = voci.stream().filter(v -> v.stessaChiave(voce)).findFirst();
                if(stessaChiave.isEmpty()) {
                    voci.add(voce);
                } else if(!stessaChiave.get().equals(voce)) {
                    throw new IllegalStateException("Profilo [" + p.getCodiceInterno() + "]: il dominio [" + d.getDominio()
                            + "] e` indicato piu` volte con intermediato [" + d.isIntermediato() + "] e URL di invocazione diverse");
                }
            }

            map.put(p.getCodiceInterno(), voci);
        }

        return map;
    }

    @Bean
    public ConfigurazioneEService configurazioneEService(Configurazione configurazione) {
        ConfigurazioneEService configurazioneEService = new ConfigurazioneEService();

        Map<String, String> pr = new HashMap<>();
        
        for(ConfigurazioneProfilo p: configurazione.getServizio().getApi().getProfili()) {
        	pr.put(p.getCodiceInterno(), p.getEtichetta());
        }
        
		configurazioneEService.setProfili(pr);
		configurazioneEService.setUrlInvocazioneProfili(toUrlInvocazioneProfili(configurazione.getServizio().getApi().getProfili()));
		configurazioneEService.setTemplateUrlInvocazione(this.templateUrlInvocazione);
		configurazioneEService.setDefaultUrlPrefixCollaudo(this.baseUrlCollaudo);
		configurazioneEService.setDefaultUrlPrefixProduzione(this.baseUrlProduzione);

		// URL di invocazione censite per ambiente: l'anagrafica sta nella configurazione,
		// alle specifiche delle API si associano i soli identificativi.
		Optional.ofNullable(configurazione.getServizio().getApi().getUrlInvocazione()).ifPresent(urlInvocazione -> {
			configurazioneEService.setEtichettaUrlInvocazioneDefault(urlInvocazione.getEtichettaDefault());
			configurazioneEService.setUrlInvocazioneCollaudo(toUrlInvocazioneConfigurate(urlInvocazione.getCollaudo()));
			configurazioneEService.setUrlInvocazioneProduzione(toUrlInvocazioneConfigurate(urlInvocazione.getProduzione()));
		});
		Optional.ofNullable(configurazione.getAdesione().getStatiSchedaAdesione()).ifPresent(list -> {
			configurazioneEService.setStatiSchedaAdesione(list.stream().collect(Collectors.toSet()));
		});
        
		Optional.ofNullable(this.getClass().getResourceAsStream(pdfLogoResource)).ifPresent(is -> {

			try {
				configurazioneEService.setPdfLogo(Base64.getEncoder().encodeToString(is.readAllBytes()));
			} catch (IOException e) {}

		});
		
        return configurazioneEService;
    }

    @Bean
    public Module jsonNullableModule() {
        return new JsonNullableModule();
    }

    /**
     * Ripristina l'omissione dei link HATEOAS vuoti (Spring Boot 4 / HATEOAS 3.x): registra un
     * mixin che applica @JsonInclude(NON_EMPTY) alla sola proprieta' {@code links} di
     * RepresentationModel, evitando che ogni response contenga "links": [].
     */
    /**
     * Accetta in lettura la vecchia chiave {@code stati_adesione} negli step del wizard, rinominata
     * in {@code stati} da quando lo schema e' condiviso con il wizard dei servizi. Registrato solo
     * sull'ObjectMapper che legge il {@code configurazione.json}: serve alla retrocompatibilita' dei
     * file di configurazione esistenti, compresi quelli dei plugin custom, non alle response.
     * Vedi {@link StepWizardStatiAliasMixin}.
     */
    public static Module stepWizardStatiAliasModule() {
        com.fasterxml.jackson.databind.module.SimpleModule module =
                new com.fasterxml.jackson.databind.module.SimpleModule("govcat-step-wizard-stati-alias");
        module.setMixInAnnotation(ConfigurazioneStepWizard.class, StepWizardStatiAliasMixin.class);
        module.setMixInAnnotation(ConfigurazioneStepWizardSezione.class, StepWizardStatiAliasMixin.class);
        return module;
    }

    @Bean
    public Module representationModelLinksModule() {
        com.fasterxml.jackson.databind.module.SimpleModule module =
                new com.fasterxml.jackson.databind.module.SimpleModule("govcat-hateoas-links-nonempty");
        module.setMixInAnnotation(org.springframework.hateoas.RepresentationModel.class,
                RepresentationModelLinksMixin.class);
        return module;
    }

    /**
     * Legge i dati di ambiente delle API in {@link APIDatiAmbienteUpdateConPresenza}, che distingue la
     * specifica assente (invariata) da quella a null (da rimuovere). Vedi {@link APIDatiAmbienteUpdateMixin}.
     */
    @Bean
    public Module apiDatiAmbienteUpdateModule() {
        com.fasterxml.jackson.databind.module.SimpleModule module =
                new com.fasterxml.jackson.databind.module.SimpleModule("govcat-api-dati-ambiente-update");
        module.setMixInAnnotation(org.govway.catalogo.servlets.model.APIDatiAmbienteUpdate.class,
                APIDatiAmbienteUpdateMixin.class);
        return module;
    }

    /**
     * Profili di autenticazione verso i sistemi esterni, dichiarati con il prefisso
     * <code>outbound.auth.&lt;nome&gt;.*</code>. Ogni integrazione li referenzia per nome con la
     * property <code>&lt;integrazione&gt;.authn.ref</code>.
     */
    @Bean
    @ConfigurationProperties(prefix="outbound.auth")
    public Properties outboundAuthProperties() {
    	return new Properties();
    }

    /**
     * Cache dei token client credentials, condivisa da tutte le integrazioni del modulo: il token
     * viene negoziato solo alla scadenza di quello in cache, mai a ogni chiamata. Deve essere un
     * singleton perche' i client http del monitoraggio vengono ricostruiti a ogni invocazione.
     */
    @Bean
    public ClientCredentialsTokenStore clientCredentialsTokenStore() {
    	return new ClientCredentialsTokenStore();
    }

    /**
     * Un profilo referenziato ma non configurato impedisce l'avvio: meglio un errore in fase di
     * deploy che una integrazione che ricade silenziosamente su credenziali diverse da quelle
     * attese.
     */
    @Bean
    public OutboundAuthRegistry outboundAuthRegistry() throws IOException {
    	return new OutboundAuthRegistry(outboundAuthProperties(), "", clientCredentialsTokenStore());
    }

    @Bean
    @ConfigurationProperties(prefix="pdnd.v1.collaudo.client.properties")
    public Properties pdndV1CollaudoClientProperties() {
    	return new Properties();
    }

    @Bean
    @ConfigurationProperties(prefix="pdnd.v1.produzione.client.properties")
    public Properties pdndV1ProduzioneClientProperties() {
    	return new Properties();
    }

    @Value("${pdnd.v1.collaudo.client.url:#{null}}")
	String pdndV1CollaudoClientUrl;
    
    @Value("${pdnd.v1.collaudo.client.username:#{null}}")
	String pdndV1CollaudoClientUsername;
    
    @Value("${pdnd.v1.collaudo.client.password:#{null}}")
	String pdndV1CollaudoClientPassword;
    
    @Value("${pdnd.v1.produzione.client.url:#{null}}")
	String pdndV1ProduzioneClientUrl;
    
    @Value("${pdnd.v1.produzione.client.username:#{null}}")
	String pdndV1ProduzioneClientUsername;
    
    @Value("${pdnd.v1.produzione.client.password:#{null}}")
	String pdndV1ProduzioneClientPassword;

    @Value("${pdnd.v1.collaudo.client.authn.ref:#{null}}")
	String pdndV1CollaudoClientAuthnRef;

    @Value("${pdnd.v1.produzione.client.authn.ref:#{null}}")
	String pdndV1ProduzioneClientAuthnRef;
    
    @Bean(name = "PDNDClientCollaudo")
    public ApiClient getApiClientStaging() throws IOException {
    	ApiClient apiClient = new ApiClient();

    	if(pdndV1CollaudoClientUrl != null) {
    		apiClient.setBasePath(pdndV1CollaudoClientUrl);
    	}

    	OutboundAuthentication autenticazione = outboundAuthRegistry().resolve(pdndV1CollaudoClientAuthnRef,
    			pdndV1CollaudoClientUsername, pdndV1CollaudoClientPassword);

    	if(autenticazione.getBasicUsername().isPresent()) {
			apiClient.addDefaultHeader("Authorization", "Basic " + new String(Base64.getEncoder().encode((pdndV1CollaudoClientUsername+":"+pdndV1CollaudoClientPassword).getBytes())));
    	}
    	
    	Properties p = pdndV1CollaudoClientProperties();
    			
    	for(String name: p.stringPropertyNames()) {
        	apiClient.addDefaultHeader(name, p.getProperty(name));
    	}

    	aggiungiAutenticazione(apiClient, autenticazione);

    	return apiClient;
    }

    /**
     * Aggiunge al client pdnd l'interceptor che autentica le richieste con il token negoziato.
     *
     * Va chiamato dopo gli header di default: l'interceptor lascia intatto un Authorization gia'
     * presente, quindi gli header custom configurati sul client mantengono la precedenza che
     * hanno oggi.
     */
    private static void aggiungiAutenticazione(ApiClient apiClient, OutboundAuthentication autenticazione) {
    	autenticazione.interceptor().ifPresent(interceptor ->
    			apiClient.setHttpClient(apiClient.getHttpClient().newBuilder().addInterceptor(interceptor).build()));
    }
    
    @Bean(name = "PDNDClientProduzione")
    public ApiClient getApiClientProduzione() throws IOException {
    	ApiClient apiClient = new ApiClient();

    	if(pdndV1ProduzioneClientUrl != null) {
    		apiClient.setBasePath(pdndV1ProduzioneClientUrl);
    	}

    	OutboundAuthentication autenticazione = outboundAuthRegistry().resolve(pdndV1ProduzioneClientAuthnRef,
    			pdndV1ProduzioneClientUsername, pdndV1ProduzioneClientPassword);

    	if(autenticazione.getBasicUsername().isPresent()) {
			apiClient.addDefaultHeader("Authorization", "Basic " + new String(Base64.getEncoder().encode((pdndV1ProduzioneClientUsername+":"+pdndV1ProduzioneClientPassword).getBytes())));
    	}

    	Properties p = pdndV1ProduzioneClientProperties();

    	for(String name: p.stringPropertyNames()) {
        	apiClient.addDefaultHeader(name, p.getProperty(name));
    	}

    	aggiungiAutenticazione(apiClient, autenticazione);

    	return apiClient;
    }

    @Bean
    @ConfigurationProperties(prefix="pdnd.v3.collaudo.client.properties")
    public Properties pdndV3CollaudoClientProperties() {
    	return new Properties();
    }

    @Bean
    @ConfigurationProperties(prefix="pdnd.v3.produzione.client.properties")
    public Properties pdndV3ProduzioneClientProperties() {
    	return new Properties();
    }

    @Value("${pdnd.v3.collaudo.client.url:#{null}}")
	String pdndV3CollaudoClientUrl;

    @Value("${pdnd.v3.collaudo.client.username:#{null}}")
	String pdndV3CollaudoClientUsername;

    @Value("${pdnd.v3.collaudo.client.password:#{null}}")
	String pdndV3CollaudoClientPassword;

    @Value("${pdnd.v3.produzione.client.url:#{null}}")
	String pdndV3ProduzioneClientUrl;

    @Value("${pdnd.v3.produzione.client.username:#{null}}")
	String pdndV3ProduzioneClientUsername;

    @Value("${pdnd.v3.produzione.client.password:#{null}}")
	String pdndV3ProduzioneClientPassword;

    @Value("${pdnd.v3.collaudo.client.authn.ref:#{null}}")
	String pdndV3CollaudoClientAuthnRef;

    @Value("${pdnd.v3.produzione.client.authn.ref:#{null}}")
	String pdndV3ProduzioneClientAuthnRef;

    @Bean(name = "PDNDClientV3Collaudo")
    public org.govway.catalogo.servlets.pdnd.v3.client.api.impl.ApiClient getApiClientV3Staging() throws IOException {
    	return getApiClientV3(pdndV3CollaudoClientUrl, pdndV3CollaudoClientUsername, pdndV3CollaudoClientPassword,
    			pdndV3CollaudoClientProperties(), pdndV3CollaudoClientAuthnRef);
    }

    @Bean(name = "PDNDClientV3Produzione")
    public org.govway.catalogo.servlets.pdnd.v3.client.api.impl.ApiClient getApiClientV3Produzione() throws IOException {
    	return getApiClientV3(pdndV3ProduzioneClientUrl, pdndV3ProduzioneClientUsername, pdndV3ProduzioneClientPassword,
    			pdndV3ProduzioneClientProperties(), pdndV3ProduzioneClientAuthnRef);
    }

    private org.govway.catalogo.servlets.pdnd.v3.client.api.impl.ApiClient getApiClientV3(String url, String username,
    		String password, Properties properties, String authnRef) throws IOException {
    	org.govway.catalogo.servlets.pdnd.v3.client.api.impl.ApiClient apiClient =
    			new org.govway.catalogo.servlets.pdnd.v3.client.api.impl.ApiClient();

    	if(url != null) {
    		apiClient.setBasePath(url);
    	}

    	OutboundAuthentication autenticazione = outboundAuthRegistry().resolve(authnRef, username, password);

    	if(autenticazione.getBasicUsername().isPresent()) {
			apiClient.addDefaultHeader("Authorization", "Basic " + new String(Base64.getEncoder().encode((username+":"+password).getBytes())));
    	}

    	for(String name: properties.stringPropertyNames()) {
        	apiClient.addDefaultHeader(name, properties.getProperty(name));
    	}

    	autenticazione.interceptor().ifPresent(interceptor ->
    			apiClient.setHttpClient(apiClient.getHttpClient().newBuilder().addInterceptor(interceptor).build()));

    	return apiClient;
    }

    /**
     * Header aggiuntivi per l'autenticazione verso keycloak di collaudo, in alternativa a
     * username e password: ogni property definisce un header con il nome che segue il prefisso.
     */
    @Bean
    @ConfigurationProperties(prefix="org.govway.api.catalogo.keycloak.collaudo.properties")
    public Properties keycloakCollaudoProperties() {
    	return new Properties();
    }

    @Bean
    @ConfigurationProperties(prefix="org.govway.api.catalogo.keycloak.produzione.properties")
    public Properties keycloakProduzioneProperties() {
    	return new Properties();
    }

    @Bean
    public org.govway.catalogo.pdnd.controllers.PDNDClientFactory pdndClientFactory() {
    	return new org.govway.catalogo.pdnd.controllers.PDNDClientFactory();
    }


}
