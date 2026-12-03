package mx.uv.fiee.uventa.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "actividad_retribucion")
@Getter @Setter
public class ActividadRetribucion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_actividad")
    private Long id;

    @Column(nullable = false, length = 40)
    private String eje;

    @Column(nullable = false, length = 140)
    private String titulo;

    @Column(nullable = false, length = 600)
    private String descripcion;

    @Column(name = "area_responsable", nullable = false, length = 140)
    private String areaResponsable;

    @Column(nullable = false, length = 600)
    private String instrucciones;

    @Column(name = "publicaciones_otorgadas", nullable = false)
    private int publicacionesOtorgadas = 5;

    @Column(nullable = false)
    private boolean activa = true;
}
