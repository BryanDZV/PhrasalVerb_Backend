package com.bryanzavala.phrasalgame.service;

import com.bryanzavala.phrasalgame.exception.GameNotFoundException;
import com.bryanzavala.phrasalgame.exception.InvalidMoveException;
import com.bryanzavala.phrasalgame.repository.PhrasalVerbRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

public class GameServiceTest {
    //objeto de la clase GameService para poder probar sus metodos
    private GameService gameService;

    @BeforeEach
    //aqui preparamos el entorno de prueba los datos falsos y el objeto de la clase GameService para poder probar sus metodos
    void setUp(){
        //almacén real de juegos en memoria para poder probar los métodos de GameService sin necesidad de una base de datos real.
        InMemoryGameStore store=new InMemoryGameStore();

        //guardamos una partida de prueba en el almacén de juegos en memoria, con un id de juego "game-1" y un mapa de cartas a verbos.
        store.save("game-1", Map.of("cardA",1L,"cardB",1L,"cardC",2L));

        //creamos un mock para pasarlo al constructor del repositorio para poder crear un objeto de la clase GameService sin necesidad de una base de datos real.
        gameService =new GameService(mock(PhrasalVerbRepository.class),store);


    }

    @Test
    void devuelveTrueSiLasCartasSonPareja(){
        //when:ejecutamos con dos cartas que son pareja.
        boolean result=gameService.validateMove("game-1","cardA","cardB");
        //then:comprobamos que el resultado es true.
        assertThat(result).isTrue();
    }
    @Test
    void lanzaGameNotFoundSiLaPartidaNoExiste(){
        //when:usamos u id que no existe
    assertThatThrownBy(()->gameService.validateMove("no-existe","cardA","cardB"))
            //then:comprobamos que lanza la excepción GameNotFoundException
            .isInstanceOf(GameNotFoundException.class)
            .hasMessageContaining("Juego No encontrado");
    }
    @Test
    void devuelveFalseSiLasCartasNoSonPareja(){
        //when: ejecutamos cuando son distintas parejas
        boolean result=gameService.validateMove("game-1","cardA","cardC");
        //then:comprobamos que el resultado es false
        assertThat(result).isFalse();
    }

    @Test
    void lanzarInvalidMoveSiEsMismoId(){
        //when:ejecutamos cuando para el mismo id de carta
        assertThatThrownBy(()->gameService.validateMove("game-1","cardA","cardA"))
        //then:comprobamos que lanza la excepción InvalidMoveException
        .isInstanceOf(InvalidMoveException.class).hasMessageContaining("No se puede seleccionar la misma carta dos veces");
    }
    @Test
    void lanzarInvalidMoveSiAlgunaCartaNoExiste(){
        //when ejecutamos cuando alguna no existe de las cartas
        assertThatThrownBy((()->gameService.validateMove("game-1","cardA","cardX")))
                //then:comprobamos que lanza la excepción InvalidMoveException
                .isInstanceOf(InvalidMoveException.class).hasMessageContaining("Jugada inválida");
    }

}
