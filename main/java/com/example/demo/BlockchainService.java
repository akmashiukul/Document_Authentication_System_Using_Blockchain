package com.example.demo;

import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.EthSendTransaction;
import org.web3j.protocol.http.HttpService;
import org.web3j.tx.RawTransactionManager;
import org.web3j.utils.Convert;
import org.web3j.utils.Numeric;

import java.io.IOException;
import java.math.BigInteger;

public class BlockchainService {

    private static final String GANACHE_URL = "http://localhost:7545";
    private static final long CHAIN_ID = 1337L;

    private final Web3j web3j;
    private final Credentials credentials;

    // ✅ Accept private key dynamically
    public BlockchainService(String privateKey) throws IOException {
        web3j = Web3j.build(new HttpService(GANACHE_URL));
        credentials = Credentials.create(privateKey);
    }

    // ... rest of your methods unchanged


    public String storeHash(String hash) throws Exception {
        byte[] hashBytes = hash.getBytes();

        BigInteger gasPrice = Convert.toWei("20", Convert.Unit.GWEI).toBigInteger();
        BigInteger gasLimit = BigInteger.valueOf(100000);

        // Get the correct nonce
        BigInteger nonce = web3j.ethGetTransactionCount(
                credentials.getAddress(),
                org.web3j.protocol.core.DefaultBlockParameterName.PENDING
        ).send().getTransactionCount();

        // Build raw transaction manually
        org.web3j.crypto.RawTransaction rawTransaction = org.web3j.crypto.RawTransaction.createTransaction(
                nonce,
                gasPrice,
                gasLimit,
                credentials.getAddress(), // to: send to self
                BigInteger.ZERO,           // value: 0 ETH
                Numeric.toHexString(hashBytes) // data: the hash
        );

        // Sign with chain ID 5777
        byte[] signedMessage = org.web3j.crypto.TransactionEncoder.signMessage(
                rawTransaction, 1337L, credentials
        );

        String hexValue = Numeric.toHexString(signedMessage);

        EthSendTransaction ethSendTransaction = web3j.ethSendRawTransaction(hexValue).send();

        if (ethSendTransaction.hasError()) {
            throw new RuntimeException("TX Error: " + ethSendTransaction.getError().getMessage());
        }

        return ethSendTransaction.getTransactionHash();
    }
    public boolean verifyHash(String fileHash) throws Exception {
        // Get total number of blocks
        BigInteger latestBlock = web3j.ethBlockNumber().send().getBlockNumber();

        // Search through all blocks
        for (BigInteger i = BigInteger.ZERO; i.compareTo(latestBlock) <= 0; i = i.add(BigInteger.ONE)) {
            org.web3j.protocol.core.methods.response.EthBlock block = web3j
                    .ethGetBlockByNumber(
                            org.web3j.protocol.core.DefaultBlockParameter.valueOf(i),
                            true)
                    .send();

            if (block.getBlock() == null) continue;

            // Check each transaction in the block
            for (org.web3j.protocol.core.methods.response.EthBlock.TransactionResult<?> txResult
                    : block.getBlock().getTransactions()) {

                org.web3j.protocol.core.methods.response.Transaction tx =
                        (org.web3j.protocol.core.methods.response.Transaction) txResult.get();

                String input = tx.getInput();
                if (input != null && !input.equals("0x")) {
                    // Decode hex back to string
                    byte[] bytes = Numeric.hexStringToByteArray(input);
                    String storedHash = new String(bytes);
                    System.out.println("Found TX data: " + storedHash);

                    if (storedHash.equals(fileHash)) {
                        return true; // Match found!
                    }
                }
            }
        }
        return false; // No match found
    }
    public void shutdown() {
        web3j.shutdown();
    }

    public String getAddress() {
        return  credentials.getAddress();
    }
}