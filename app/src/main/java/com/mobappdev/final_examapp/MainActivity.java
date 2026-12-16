package com.mobappdev.final_examapp;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    FirebaseAuth auth;
    FirebaseFirestore db;

    String userName = "";
    String userEmail = "";
    String userRole = "";
    String membershipId = "non-member";

    ArrayList<String> membershipNames = new ArrayList<>();
    ArrayList<String> membershipIds = new ArrayList<>();

    Spinner membershipSpinner;
    boolean membershipLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        if (auth.getCurrentUser() != null) {
            loadUser();
        } else {
            showLogin();
        }
    }

    // =========================
    // LOGIN
    // =========================

    void showLogin() {

        setContentView(R.layout.activity_main);

        EditText email = findViewById(R.id.etEmail);
        EditText password = findViewById(R.id.etPassword);

        findViewById(R.id.btnLogin).setOnClickListener(v -> {

            String e = email.getText().toString().trim();
            String p = password.getText().toString();

            if (e.isEmpty() || p.isEmpty()) {
                toast("Please enter email and password");
                return;
            }

            auth.signInWithEmailAndPassword(e, p)
                    .addOnSuccessListener(result -> loadUser())
                    .addOnFailureListener(error ->
                            toast(error.getMessage()));
        });

        findViewById(R.id.btnGoRegister)
                .setOnClickListener(v -> showRegister());
    }

    // =========================
    // REGISTRATION
    // =========================

    void showRegister() {

        setContentView(R.layout.activity_register);

        EditText name = findViewById(R.id.etName);
        EditText email = findViewById(R.id.etRegEmail);
        EditText password = findViewById(R.id.etRegPassword);

        Spinner roleSpinner = findViewById(R.id.spRole);
        membershipSpinner = findViewById(R.id.spMembership);

        String[] roles = {"Customer", "Admin"};

        ArrayAdapter<String> roleAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_dropdown_item,
                        roles
                );

        roleSpinner.setAdapter(roleAdapter);

        loadMembershipOptions(roleSpinner);

        membershipSpinner.setEnabled(false);

        roleSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        membershipSpinner.setEnabled(
                                position == 0 && membershipLoaded
                        );
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                    }
                }
        );

        findViewById(R.id.btnRegister).setOnClickListener(v -> {

            String n = name.getText().toString().trim();
            String e = email.getText().toString().trim();
            String p = password.getText().toString();

            String role = roleSpinner.getSelectedItem()
                    .toString().toLowerCase(Locale.ROOT);

            if (n.isEmpty() || e.isEmpty() || p.isEmpty()) {
                toast("Please complete all fields");
                return;
            }

            if (p.length() < 6) {
                toast("Password must contain at least 6 characters");
                return;
            }

            if (role.equals("customer") && !membershipLoaded) {
                toast("Please wait for memberships to load");
                return;
            }

            String selectedMembership = "non-member";

            if (role.equals("customer")) {

                int position =
                        membershipSpinner.getSelectedItemPosition();

                if (position >= 0 && position < membershipIds.size()) {
                    selectedMembership = membershipIds.get(position);
                }
            }

            String finalMembership = selectedMembership;

            auth.createUserWithEmailAndPassword(e, p)
                    .addOnSuccessListener(result -> {

                        String uid = auth.getCurrentUser().getUid();

                        Map<String, Object> user = new HashMap<>();

                        user.put("name", n);
                        user.put("email", e);
                        user.put("role", role);
                        user.put("membershipId", finalMembership);

                        db.collection("users")
                                .document(uid)
                                .set(user)
                                .addOnSuccessListener(unused -> {
                                    toast("Registration successful");
                                    loadUser();
                                })
                                .addOnFailureListener(error -> {
                                    toast(error.getMessage());
                                    auth.signOut();
                                    showLogin();
                                });

                    })
                    .addOnFailureListener(error ->
                            toast(error.getMessage()));
        });

        findViewById(R.id.btnBackLogin)
                .setOnClickListener(v -> showLogin());
    }

    // =========================
    // LOAD MEMBERSHIPS
    // =========================

    void loadMembershipOptions(Spinner roleSpinner) {

        membershipLoaded = false;

        membershipNames.clear();
        membershipIds.clear();

        membershipNames.add("Non-Member");
        membershipIds.add("non-member");

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_dropdown_item,
                        membershipNames
                );

        membershipSpinner.setAdapter(adapter);

        db.collection("memberships")
                .get()
                .addOnSuccessListener(snapshot -> {

                    for (DocumentSnapshot doc : snapshot) {

                        String name = doc.getString("name");

                        if (name != null) {
                            membershipNames.add(name);
                            membershipIds.add(doc.getId());
                        }
                    }

                    membershipLoaded = true;
                    adapter.notifyDataSetChanged();

                    if (membershipSpinner != null && roleSpinner != null) {
                        membershipSpinner.setEnabled(roleSpinner.getSelectedItemPosition() == 0);
                    }
                })
                .addOnFailureListener(error -> {
                    membershipLoaded = true;
                    adapter.notifyDataSetChanged();

                    if (membershipSpinner != null && roleSpinner != null) {
                        membershipSpinner.setEnabled(roleSpinner.getSelectedItemPosition() == 0);
                    }
                });
    }

    // =========================
    // LOAD USER PROFILE
    // =========================

    void loadUser() {

        if (auth.getCurrentUser() == null) {
            showLogin();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(doc -> {

                    if (!doc.exists()) {
                        toast("User profile not found");
                        auth.signOut();
                        showLogin();
                        return;
                    }

                    userName = doc.getString("name");
                    userEmail = doc.getString("email");
                    userRole = doc.getString("role");
                    membershipId = doc.getString("membershipId");

                    if (userName == null) userName = "";
                    if (userEmail == null) userEmail = "";
                    if (membershipId == null) {
                        membershipId = "non-member";
                    }

                    if ("admin".equals(userRole)) {
                        showAdmin();
                    } else if ("customer".equals(userRole)) {
                        showCustomer();
                    } else {
                        toast("Invalid account role");
                        auth.signOut();
                        showLogin();
                    }
                })
                .addOnFailureListener(error ->
                        toast(error.getMessage()));
    }

    // =========================
    // ADMIN DASHBOARD
    // =========================

    void showAdmin() {

        setContentView(R.layout.activity_admin);

        TextView welcome = findViewById(R.id.tvAdminWelcome);

        welcome.setText("Welcome, " + userName);

        findViewById(R.id.btnAddMembership)
                .setOnClickListener(v -> showAddMembership());

        findViewById(R.id.btnViewMembership)
                .setOnClickListener(v -> viewMemberships());

        findViewById(R.id.btnAdminLogout)
                .setOnClickListener(v -> logout());
    }

    // =========================
    // ADD MEMBERSHIP
    // =========================

    void showAddMembership() {

        setContentView(R.layout.activity_membership);

        EditText name =
                findViewById(R.id.etMembershipName);

        EditText discount =
                findViewById(R.id.etDiscount);

        EditText benefit =
                findViewById(R.id.etBenefit);

        findViewById(R.id.btnSaveMembership)
                .setOnClickListener(v -> {

                    String n = name.getText().toString().trim();
                    String d = discount.getText().toString().trim();
                    String b = benefit.getText().toString().trim();

                    if (n.isEmpty() || d.isEmpty() || b.isEmpty()) {
                        toast("Please complete all fields");
                        return;
                    }

                    int percentage;

                    try {
                        percentage = Integer.parseInt(d);
                    } catch (NumberFormatException ex) {
                        toast("Invalid discount");
                        return;
                    }

                    if (percentage < 0 || percentage > 100) {
                        toast("Discount must be between 0 and 100");
                        return;
                    }

                    Map<String, Object> membership =
                            new HashMap<>();

                    membership.put("name", n);
                    membership.put("discount", percentage);
                    membership.put("benefit", b);

                    db.collection("memberships")
                            .add(membership)
                            .addOnSuccessListener(result -> {
                                toast("Membership added successfully");
                                showAdmin();
                            })
                            .addOnFailureListener(error ->
                                    toast(error.getMessage()));
                });

        findViewById(R.id.btnBackAdmin)
                .setOnClickListener(v -> showAdmin());
    }

    // =========================
    // VIEW MEMBERSHIPS
    // =========================

    void viewMemberships() {

        db.collection("memberships")
                .get()
                .addOnSuccessListener(snapshot -> {

                    StringBuilder result = new StringBuilder();

                    for (DocumentSnapshot doc : snapshot) {

                        String name = doc.getString("name");
                        String benefit = doc.getString("benefit");
                        Long discount = doc.getLong("discount");

                        result.append("Membership: ")
                                .append(name)
                                .append("\nDiscount: ")
                                .append(discount == null ? 0 : discount)
                                .append("%\nBenefit: ")
                                .append(benefit)
                                .append("\n\n");
                    }

                    if (snapshot.isEmpty()) {
                        result.append("No memberships available.");
                    }

                    new AlertDialog.Builder(this)
                            .setTitle("Membership List")
                            .setMessage(result.toString())
                            .setPositiveButton("CLOSE", null)
                            .show();
                })
                .addOnFailureListener(error ->
                        toast(error.getMessage()));
    }

    // =========================
    // CUSTOMER DASHBOARD
    // =========================

    void showCustomer() {

        setContentView(R.layout.activity_customer);

        TextView welcome =
                findViewById(R.id.tvCustomerWelcome);

        TextView profile =
                findViewById(R.id.tvProfile);

        TextView products =
                findViewById(R.id.tvProducts);

        welcome.setText("Welcome, " + userName);

        profile.setText(
                "Customer Profile\n\n" +
                        "Name: " + userName +
                        "\nEmail: " + userEmail +
                        "\nMembership: Loading..."
        );

        db.collection("memberships")
                .document(membershipId)
                .get()
                .addOnSuccessListener(doc -> {

                    String membership = "Non-Member";

                    if (doc.exists()) {
                        String value = doc.getString("name");

                        if (value != null) {
                            membership = value;
                        }
                    }

                    profile.setText(
                            "Customer Profile\n\n" +
                                    "Name: " + userName +
                                    "\nEmail: " + userEmail +
                                    "\nMembership: " + membership
                    );
                });

        findViewById(R.id.btnViewProducts)
                .setOnClickListener(v -> showProducts(products));

        findViewById(R.id.btnCustomerLogout)
                .setOnClickListener(v -> logout());
    }

    // =========================
    // VIEW PRODUCTS AND PRICES
    // =========================

    void showProducts(TextView productView) {

        productView.setText("Loading products...");

        db.collection("memberships")
                .document(membershipId)
                .get()
                .addOnSuccessListener(memberDoc -> {

                    int discount = 0;

                    if (memberDoc.exists()) {

                        Long value = memberDoc.getLong("discount");

                        if (value != null) {
                            discount = value.intValue();
                        }
                    }

                    final int finalDiscount = discount;

                    db.collection("products")
                            .get()
                            .addOnSuccessListener(snapshot -> {

                                StringBuilder result = new StringBuilder();

                                for (DocumentSnapshot doc : snapshot) {

                                    String name = doc.getString("name");

                                    Number priceValue =
                                            (Number) doc.get("normalPrice");

                                    if (priceValue == null) continue;

                                    double normalPrice =
                                            priceValue.doubleValue();

                                    double specialPrice =
                                            normalPrice *
                                                    (100 - finalDiscount) / 100.0;

                                    result.append("Product: ")
                                            .append(name)
                                            .append("\nNormal Price: Rp")
                                            .append(String.format(
                                                    Locale.US,
                                                    "%,.0f",
                                                    normalPrice
                                            ))
                                            .append("\n");

                                    if (finalDiscount > 0) {

                                        result.append("Member Discount: ")
                                                .append(finalDiscount)
                                                .append("%\nSpecial Price: Rp")
                                                .append(String.format(
                                                        Locale.US,
                                                        "%,.0f",
                                                        specialPrice
                                                ));

                                    } else {

                                        result.append("Price: Rp")
                                                .append(String.format(
                                                        Locale.US,
                                                        "%,.0f",
                                                        normalPrice
                                                ));
                                    }

                                    result.append("\n\n--------------------\n\n");
                                }

                                if (snapshot.isEmpty()) {
                                    result.append("No products available.");
                                }

                                productView.setText(result.toString());
                            })
                            .addOnFailureListener(error -> {
                                productView.setText("Failed to load products.");
                                toast(error.getMessage());
                            });
                })
                .addOnFailureListener(error -> {
                    productView.setText("Failed to load membership.");
                    toast(error.getMessage());
                });
    }


    void logout() {

        auth.signOut();

        userName = "";
        userEmail = "";
        userRole = "";
        membershipId = "non-member";

        showLogin();
    }


    void toast(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}
