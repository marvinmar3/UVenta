package mx.uv.fiee.uventa.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Publicación que una persona guardó para verla después. La llave (usuario, publicación) evita duplicados. */
@Entity
@Table(name = "favorito")
@Getter @Setter
public class Favorito {

    @EmbeddedId
    private Llave id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("usuarioId")
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("publicacionId")
    @JoinColumn(name = "id_publicacion")
    private Publicacion publicacion;

    @Column(nullable = false, updatable = false)
    private Instant fecha = Instant.now();

    @Embeddable
    @Getter @Setter @NoArgsConstructor @EqualsAndHashCode
    public static class Llave implements Serializable {
        @Column(name = "id_usuario")
        private Long usuarioId;

        @Column(name = "id_publicacion")
        private Long publicacionId;

        public Llave(Long usuarioId, Long publicacionId) {
            this.usuarioId = usuarioId;
            this.publicacionId = publicacionId;
        }
    }
}
