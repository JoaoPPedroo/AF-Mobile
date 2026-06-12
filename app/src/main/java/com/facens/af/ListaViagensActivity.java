package com.facens.af;

import android.content.Intent;
import android.os.Bundle;
import android.widget.*;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.*;

import java.util.ArrayList;
import java.util.List;

public class ListaViagensActivity extends AppCompatActivity {

    private ListView listView;
    private Button btnNova;

    private FirebaseFirestore db;
    private CollectionReference viagensRef;

    private final List<DocumentSnapshot> documentos = new ArrayList<>();
    private final List<String> itens = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    private ListenerRegistration listenerRegistration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lista_viagens);

        listView = findViewById(R.id.listViewViagens);
        btnNova  = findViewById(R.id.btnNovaViagem);

        db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), "viagens");
        viagensRef = db.collection("viagens");

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, itens);
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((parent, view, position, id) ->
                abrirEdicao(documentos.get(position)));

        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            DocumentSnapshot docAlvo  = documentos.get(position);
            String tituloAlvo = docAlvo.getString("titulo");

            new AlertDialog.Builder(this)
                    .setTitle("Excluir viagem")
                    .setMessage("Deseja excluir \"" + tituloAlvo + "\"?")
                    .setPositiveButton("Excluir", (dialog, which) -> excluir(docAlvo))
                    .setNegativeButton("Cancelar", null)
                    .show();
            return true;
        });

        btnNova.setOnClickListener(v ->
                startActivity(new Intent(this, MainActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        iniciarListenerTempoReal();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (listenerRegistration != null) {
            listenerRegistration.remove();
            listenerRegistration = null;
        }
    }

    private void iniciarListenerTempoReal() {
        listenerRegistration = viagensRef
                .orderBy("data", Query.Direction.DESCENDING)
                .addSnapshotListener((querySnapshot, error) -> {

                    if (error != null) {
                        Toast.makeText(this, "Erro ao carregar: " + error.getMessage(),
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (querySnapshot == null) return;

                    documentos.clear();
                    itens.clear();

                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        documentos.add(doc);

                        String titulo      = doc.getString("titulo");
                        String data        = doc.getString("data");
                        String categoria   = doc.getString("categoria");
                        String temperatura = doc.getString("temperatura");
                        String clima       = doc.getString("clima");
                        Boolean favorito   = doc.getBoolean("favorito");
                        Double lat         = doc.getDouble("latitude");
                        Double lon         = doc.getDouble("longitude");

                        String linha = (Boolean.TRUE.equals(favorito) ? "⭐ " : "")
                                + titulo + "\n"
                                + "📅 " + data + "  |  📂 " + categoria + "\n"
                                + "🌡 " + temperatura + "  |  🌤 " + clima + "\n"
                                + "📍 " + String.format("%.5f", lat) + ", " + String.format("%.5f", lon);

                        itens.add(linha);
                    }

                    adapter.notifyDataSetChanged();
                });
    }

    private void abrirEdicao(DocumentSnapshot doc) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("editId",      doc.getId());
        intent.putExtra("titulo",      doc.getString("titulo"));
        intent.putExtra("descricao",   doc.getString("descricao"));
        intent.putExtra("data",        doc.getString("data"));
        intent.putExtra("categoria",   doc.getString("categoria"));
        intent.putExtra("temperatura", doc.getString("temperatura"));
        intent.putExtra("clima",       doc.getString("clima"));
        intent.putExtra("favorito",    Boolean.TRUE.equals(doc.getBoolean("favorito")));
        Double lat = doc.getDouble("latitude");
        Double lon = doc.getDouble("longitude");
        intent.putExtra("latitude",  lat != null ? lat : 0.0);
        intent.putExtra("longitude", lon != null ? lon : 0.0);
        startActivity(intent);
    }

    private void excluir(DocumentSnapshot docAlvo) {
        viagensRef.document(docAlvo.getId())
                .delete()
                .addOnSuccessListener(unused ->
                        Toast.makeText(this, "Viagem excluída.", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Erro ao excluir: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show());
    }
}