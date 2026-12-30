package dev.bladecraft.anatomy;

/** Implemented on vanilla ModelPart by ModelPartMixin: the key under which its parent holds it. */
public interface NamedModelPart {
    String bladecraft$name();
    void bladecraft$name(String name);
}
