package batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import org.govway.catalogo.core.dto.DTOAdesione;
import org.govway.catalogo.core.dto.DTOApi;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.DominioEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

import configuratore.GruppoServizio;

/**
 * Verifica la mappatura dei soggetti verso GovWay in {@link AdesioneDTOConverter#setSoggetti()}
 * dopo il rework: per le fruizioni l'erogatore è l'ente erogatore indicato sul servizio e il
 * fruitore è il soggetto referente (interno) del dominio; per le erogazioni nulla cambia.
 */
class AdesioneDTOConverterSoggettiTest {

    private AdesioneDTOConverter buildConverter(AdesioneEntity adesione) throws Exception {
        AdesioneDTOConverter converter = new AdesioneDTOConverter(adesione, null);
        converter.setDto(new DTOAdesione(null, null, null, null, null, null, null, null));

        // La factory restituisce come "nomeGateway" il nome del soggetto, così da poter
        // distinguere quale soggetto finisce in ciascuno slot del DTO.
        SoggettoDTOFactory factory = mock(SoggettoDTOFactory.class);
        when(factory.getNomeGateway(ArgumentMatchers.any(SoggettoEntity.class)))
                .thenAnswer(inv -> ((SoggettoEntity) inv.getArgument(0)).getNome());
        when(factory.getTipoGateway(ArgumentMatchers.any(SoggettoEntity.class), ArgumentMatchers.any())).thenReturn("tipo");

        Field f = AdesioneDTOConverter.class.getDeclaredField("soggettoDTOFactory");
        f.setAccessible(true);
        f.set(converter, factory);
        return converter;
    }

    private SoggettoEntity soggetto(String nome) {
        SoggettoEntity s = new SoggettoEntity();
        s.setNome(nome);
        return s;
    }

    @Test
    void fruizione_erogatoreDalServizio_fruitoreDalReferenteDominio() throws Exception {
        AdesioneEntity adesione = new AdesioneEntity();
        ServizioEntity servizio = new ServizioEntity();
        servizio.setFruizione(true);

        DominioEntity dominio = new DominioEntity();
        dominio.setSoggettoReferente(soggetto("REFERENTE_DOMINIO"));
        servizio.setDominio(dominio);
        servizio.setSoggettoErogatore(soggetto("EROGATORE_SERVIZIO"));

        adesione.setServizio(servizio);
        adesione.setSoggetto(soggetto("ADERENTE"));

        AdesioneDTOConverter converter = buildConverter(adesione);
        converter.setSoggetti();
        DTOAdesione dto = converter.getDto();

        // erogatore = ente erogatore (provider) indicato sul servizio
        assertEquals("EROGATORE_SERVIZIO", dto.getSoggettoErogatore().getNomeGateway());
        // fruitore = soggetto interno = referente del dominio
        assertEquals("REFERENTE_DOMINIO", dto.getSoggettoFruitore().getNomeGateway());
        // aderente invariato
        assertEquals("ADERENTE", dto.getSoggettoAderente().getNomeGateway());
    }

    @Test
    void erogazione_erogatoreDalReferenteDominio_nessunFruitore() throws Exception {
        AdesioneEntity adesione = new AdesioneEntity();
        ServizioEntity servizio = new ServizioEntity();
        servizio.setFruizione(false);

        DominioEntity dominio = new DominioEntity();
        dominio.setSoggettoReferente(soggetto("REFERENTE_DOMINIO"));
        servizio.setDominio(dominio);

        adesione.setServizio(servizio);
        adesione.setSoggetto(soggetto("ADERENTE"));

        AdesioneDTOConverter converter = buildConverter(adesione);
        converter.setSoggetti();
        DTOAdesione dto = converter.getDto();

        assertEquals("REFERENTE_DOMINIO", dto.getSoggettoErogatore().getNomeGateway());
        assertNull(dto.getSoggettoFruitore());
        assertEquals("ADERENTE", dto.getSoggettoAderente().getNomeGateway());
    }

    // ==================== Issue 479: soggetti GovWay della singola API ====================

    private DTOApi dtoApi() {
        return new DTOApi("api", 1, DTOApi.RUOLO.EROGATO_SOGGETTO_DOMINIO, DTOApi.PROTOCOLLO.OPENAPI_3, Map.of(), List.of());
    }

    private AdesioneEntity adesione(boolean fruizione) {
        AdesioneEntity adesione = new AdesioneEntity();
        ServizioEntity servizio = new ServizioEntity();
        servizio.setFruizione(fruizione);
        DominioEntity dominio = new DominioEntity();
        dominio.setSoggettoReferente(soggetto("REFERENTE_DOMINIO"));
        servizio.setDominio(dominio);
        if(fruizione) {
            servizio.setSoggettoErogatore(soggetto("EROGATORE_SERVIZIO"));
        }
        adesione.setServizio(servizio);
        adesione.setSoggetto(soggetto("ADERENTE"));
        return adesione;
    }

    private ApiEntity api(String soggetto) {
        ApiEntity api = new ApiEntity();
        api.setSoggetto(soggetto != null ? soggetto(soggetto) : null);
        return api;
    }

    @Test
    void erogazione_erogatoreDellaSingolaApi() throws Exception {
        AdesioneDTOConverter converter = buildConverter(adesione(false));
        converter.setSoggetti();

        DTOApi apiDto = dtoApi();
        converter.setSoggettiApi(apiDto, api("SOGGETTO_API"));

        assertEquals("SOGGETTO_API", apiDto.getSoggettoErogatore().getNomeGateway());
        assertNull(apiDto.getSoggettoFruitore());

        // il configuratore usa i soggetti dell'API al posto di quelli dell'adesione
        GruppoServizio gruppo = new GruppoServizio().adesione(converter.getDto()).api(apiDto);
        assertEquals("SOGGETTO_API", gruppo.getSoggettoErogatore().getNomeGateway());
        assertFalse(gruppo.isFruizione());
    }

    @Test
    void fruizione_fruitoreDellaSingolaApi() throws Exception {
        AdesioneDTOConverter converter = buildConverter(adesione(true));
        converter.setSoggetti();

        DTOApi apiDto = dtoApi();
        converter.setSoggettiApi(apiDto, api("SOGGETTO_API"));

        GruppoServizio gruppo = new GruppoServizio().adesione(converter.getDto()).api(apiDto);
        assertEquals("EROGATORE_SERVIZIO", gruppo.getSoggettoErogatore().getNomeGateway());
        assertEquals("SOGGETTO_API", gruppo.getSoggettoFruitore().getNomeGateway());
        assertTrue(gruppo.isFruizione());
    }

    @Test
    void apiSenzaSoggetto_valgonoISoggettiDellAdesione() throws Exception {
        AdesioneDTOConverter converter = buildConverter(adesione(false));
        converter.setSoggetti();

        DTOApi apiDto = dtoApi();
        converter.setSoggettiApi(apiDto, api(null));

        assertNull(apiDto.getSoggettoErogatore());
        GruppoServizio gruppo = new GruppoServizio().adesione(converter.getDto()).api(apiDto);
        assertEquals("REFERENTE_DOMINIO", gruppo.getSoggettoErogatore().getNomeGateway());
    }
}
