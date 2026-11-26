package com.majordaftapps.sshpeaches.app.testkeys

/**
 * Test-only keys written by OpenSSH 9.6 `ssh-keygen` (OpenSSH format, legacy PEM with `-m PEM`, PKCS#8 with
 * `-m PKCS8`), for import tests. They guard nothing. The same file is kept in src/test and src/androidTest.
 */
object ImportedKeyFixtures {
    const val PASSPHRASE = "correct horse battery"

    class Fixture(val name: String, val privateKey: String, val publicKey: String, val passphrase: String?)

    private val OSSH_ECDSA = Fixture(
        name = "ossh_ecdsa",
        privateKey = """
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAABG5vbmUAAAAEbm9uZQAAAAAAAAABAAAAaAAAABNlY2RzYS
            1zaGEyLW5pc3RwMjU2AAAACG5pc3RwMjU2AAAAQQQP1npcCvw11GHXEv6DInG2dIyYvsdm
            4ebP+9eoUAENkt2/7oKn8k4N0JzNgTz1uMalci9j0LlvJ8I75xz8OWOpAAAAoNe1u5fXtb
            uXAAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBA/WelwK/DXUYdcS
            /oMicbZ0jJi+x2bh5s/716hQAQ2S3b/ugqfyTg3QnM2BPPW4xqVyL2PQuW8nwjvnHPw5Y6
            kAAAAgYZeAUZqw4wqm6A4WqvR0Wv1qD4hhxiImjPLsoqECAx8AAAAHZml4dHVyZQE=
            -----END OPENSSH PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBA/WelwK/DXUYdcS/oMicbZ0jJi+x2bh5s/716hQAQ2S3b/ugqfyTg3QnM2BPPW4xqVyL2PQuW8nwjvnHPw5Y6k= fixture",
        passphrase = null
    )

    private val OSSH_ECDSA_PASS = Fixture(
        name = "ossh_ecdsa_pass",
        privateKey = """
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAACmFlczI1Ni1jdHIAAAAGYmNyeXB0AAAAGAAAABCafrtUiz
            tB8OpGEOEVLXcAAAAAGAAAAAEAAABoAAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlz
            dHAyNTYAAABBBCNdiU+OGGW6js8pUePFa5SEipypjZ37DS+BNnZdbaMFZXF3EAsn4gkQxC
            MxkwSgUH2xpnx74DH6RXqE+WkSMSgAAACgMoMJZrrvv1HGh4rLBA5rU+9B1d4+dcSxeVrX
            AzyE4q/eCAI2cMJihsJkdmtoCcW+vYSG53L5Ct1MlyYDOAap+O6ajsDGc7nMDSrB7P2kgR
            bMhbWqBkbT9YVTHGRwpJyBi64i/A3tTuicY2w+NcKVmnOIb3iOUiblslEvk6J6z8pZZYjS
            ErXbIe2dkDf7Tn3vo1JX6WxpZWpEFdUDDSidOw==
            -----END OPENSSH PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBCNdiU+OGGW6js8pUePFa5SEipypjZ37DS+BNnZdbaMFZXF3EAsn4gkQxCMxkwSgUH2xpnx74DH6RXqE+WkSMSg= fixture",
        passphrase = PASSPHRASE
    )

    private val OSSH_ED25519 = Fixture(
        name = "ossh_ed25519",
        privateKey = """
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAABG5vbmUAAAAEbm9uZQAAAAAAAAABAAAAMwAAAAtzc2gtZW
            QyNTUxOQAAACCVeloOsXZsoQGrWMiLIYdcpf8sfBek34zzzbFIKZ7qEAAAAJCHk7K8h5Oy
            vAAAAAtzc2gtZWQyNTUxOQAAACCVeloOsXZsoQGrWMiLIYdcpf8sfBek34zzzbFIKZ7qEA
            AAAEBHex7j5GAxoi8a8u/NWI3GRw8mS1DuJFEar2JW/BmhWJV6Wg6xdmyhAatYyIshh1yl
            /yx8F6TfjPPNsUgpnuoQAAAAB2ZpeHR1cmUBAgMEBQY=
            -----END OPENSSH PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIJV6Wg6xdmyhAatYyIshh1yl/yx8F6TfjPPNsUgpnuoQ fixture",
        passphrase = null
    )

    private val OSSH_ED25519_PASS = Fixture(
        name = "ossh_ed25519_pass",
        privateKey = """
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAACmFlczI1Ni1jdHIAAAAGYmNyeXB0AAAAGAAAABAWrlN8L7
            xwuRU3de4jrciQAAAAGAAAAAEAAAAzAAAAC3NzaC1lZDI1NTE5AAAAINx+wYD+9IOd4f+z
            Q72sAZaWm8SqUobGM/QKdOMoaUJcAAAAkGlURoh0O+cUrmJbsJJwSGWTDQTG973HJ1eixr
            v+Nq4SjrUz0YD5NNO2zc4ssygAD4PcoJw+n76BinhT/kYi2kl43AN+kMekK2GiU0xTxFu1
            vNo0ZSCAFbq/lWiVnjjXv6iquqnDUosRbvMA4a9QaKbGWguM/qVQsgkGj9LDjaxGZXoTq6
            cWjoKHHHG254682Q==
            -----END OPENSSH PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAINx+wYD+9IOd4f+zQ72sAZaWm8SqUobGM/QKdOMoaUJc fixture",
        passphrase = PASSPHRASE
    )

    private val OSSH_RSA = Fixture(
        name = "ossh_rsa",
        privateKey = """
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAABG5vbmUAAAAEbm9uZQAAAAAAAAABAAABFwAAAAdzc2gtcn
            NhAAAAAwEAAQAAAQEAu9iiSRFhzHoTNNFKPuNCi6VkyjoR7jL+MgHpBv8sWUcUzQnHq0Zi
            6hSLKINPGBmc5fXZ+VbrGflEj6Ip7/1BJQzRDolpVR34pc2TvSpmcMNFYDeJVgQvbRd+cx
            bXA1YOJXvbkAEJwG6PyS8ZM+2TAPhG1h74S7/g/zdkWBEL4bkGnFC4fv1nhkZqeU93lZvG
            weK1the1ZzE7PJD/xBl+sQPcA2orvuSf4CePj+tBBzVlLVaG89UtloYZZ24x0GCCMQwr8/
            QookvQmstP+nszcUW4X0sCQ6UHujvKfEDG9yPMWi3UZyyqIheBYhiHN8BKuGdhCMHmXDUi
            tUrZnG71BwAAA8CKlrPiipaz4gAAAAdzc2gtcnNhAAABAQC72KJJEWHMehM00Uo+40KLpW
            TKOhHuMv4yAekG/yxZRxTNCcerRmLqFIsog08YGZzl9dn5VusZ+USPoinv/UElDNEOiWlV
            HfilzZO9KmZww0VgN4lWBC9tF35zFtcDVg4le9uQAQnAbo/JLxkz7ZMA+EbWHvhLv+D/N2
            RYEQvhuQacULh+/WeGRmp5T3eVm8bB4rW2F7VnMTs8kP/EGX6xA9wDaiu+5J/gJ4+P60EH
            NWUtVobz1S2WhhlnbjHQYIIxDCvz9CiiS9Cay0/6ezNxRbhfSwJDpQe6O8p8QMb3I8xaLd
            RnLKoiF4FiGIc3wEq4Z2EIweZcNSK1StmcbvUHAAAAAwEAAQAAAQAciVh+CSn2SkVIrNK+
            ov+k/0dEgXXf3ddH+YpRCcrO9UFvtKCkoFi+fsh1Kx2E578yIBsxCcdFdty3hUchsjOHUV
            8g+jcKOzde2NAs2JgfYUrUxxsR+ijKRdtr2HhphVU41IwSYFX+6czmH0WQ4fKHHzCDrsjB
            mTCxFNUlm9FWROZPYqw5FoHu59Utls5kXj7ovgIq2loycyKggy4fyqdKWJJggaLLf+Kp1n
            9Wk5A9vuxCDlxtHI1H8Mk193OcMq2oCBCUwBEM/2EGScH2ljYp5y3ddl8cgXkkydzbLz1n
            +ZVYV3OWkx4D77y/wmJGXwt+l+ld8rAx7M3cQcAAZH8BAAAAgQD3ZKfBW41BxFeyY+7s1D
            URlNRmyVzZI0YEmfOzyicd/Eo64fPfh8RCp+8Ki5PrmNUfSnzl/QsrKpD+NcwC7ezMaRk0
            ceLiRYNQSl/gl0ZKBQ7ztRDwGcKHGzqPdcYrGS6dg9PfSgIWLP7sHbU8i5cuqh0LWBDp1p
            2IpD5f7MciCAAAAIEA+bRegDde5tVf/2/8ELPQE53q0rDg6uCJxFn08vq+Y1J9nU8f7O3/
            mCWV/Tz1pjb8ijtz1IOB197o6xENMi4c64cOifp6N/LyutYW7AWH5C1wbAr0/Ekca9ltM+
            Tk7mCBUMOmoYI03B3Qw5t+ZYhCfelKJv15GC5NsIVCOVQwWaEAAACBAMCVBZDx322GK70T
            gjNFcYRECOKwjZJZDmRhe6+7Pr5DEPl07rl9aY0v5L/B3NkBaDgAUgXDTWkkyk29UTi53H
            uLS+ND0nMtbyV2Qmxhw5EWcNEyzM2k8f2HqMyP2Rry0QqA6JobNF6m11WZXocUJm4kfz8J
            OdYvoHu5w2ZSNV2nAAAAB2ZpeHR1cmUBAgM=
            -----END OPENSSH PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ssh-rsa AAAAB3NzaC1yc2EAAAADAQABAAABAQC72KJJEWHMehM00Uo+40KLpWTKOhHuMv4yAekG/yxZRxTNCcerRmLqFIsog08YGZzl9dn5VusZ+USPoinv/UElDNEOiWlVHfilzZO9KmZww0VgN4lWBC9tF35zFtcDVg4le9uQAQnAbo/JLxkz7ZMA+EbWHvhLv+D/N2RYEQvhuQacULh+/WeGRmp5T3eVm8bB4rW2F7VnMTs8kP/EGX6xA9wDaiu+5J/gJ4+P60EHNWUtVobz1S2WhhlnbjHQYIIxDCvz9CiiS9Cay0/6ezNxRbhfSwJDpQe6O8p8QMb3I8xaLdRnLKoiF4FiGIc3wEq4Z2EIweZcNSK1StmcbvUH fixture",
        passphrase = null
    )

    private val OSSH_RSA_PASS = Fixture(
        name = "ossh_rsa_pass",
        privateKey = """
            -----BEGIN OPENSSH PRIVATE KEY-----
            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
            1E48futQ==
            -----END OPENSSH PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ssh-rsa AAAAB3NzaC1yc2EAAAADAQABAAABAQDAxnuTnSeHsqYFECXAcxCcZJ9AsaP6CDUh6WyRGn7eWFsEKobBHU6s4ypAEsIcnrkCmdZXwrdwbiY/K5igmlaJ2+3ng5vpnsudUpmm3Eh8m6L0manqSVNSvVYzEdzWsLpn8tSoi2wTLkdXOy5bDuBH5XaDlSTitvALpr+MmfeG+CWAGoFYzyr9+oSarWngEXb+ORukLGYwbyM7Lt+UTcgAkT2UXKddYdhwDxzhY3ZInklnXcgBLrHIPIMsXRNWgQDHoV5vTFbqAti5TW2xJKWiYnVl/oBXsxEkplo5XhuZoG/Ky5CTO08g+OiG7jtEXLgVn2ZNUco7J5daSkWK5Lmd fixture",
        passphrase = PASSPHRASE
    )

    private val P8_ECDSA_PASS = Fixture(
        name = "p8_ecdsa_pass",
        privateKey = """
            -----BEGIN ENCRYPTED PRIVATE KEY-----
            MIHsMFcGCSqGSIb3DQEFDTBKMCkGCSqGSIb3DQEFDDAcBAg60ecTbx6r0AICCAAw
            DAYIKoZIhvcNAgkFADAdBglghkgBZQMEAQIEEGd+BCqVSxSkgBsxTE2NEowEgZBs
            0F+NUXhNMSvWv2iwYb57mYcVinem4JbGO9ZS2Y8f78XkMvdxoSwJrLDlFN9sWf4G
            npmHz5zhM4WA67SIkoVnKSf307WOsNDvu4oSsvl/if+KcwjiwbztFbcQchaNWWJZ
            ecY82dJqjsHyyfzDS8EV6QGu6Bx1ww9tcY2eO4f80Hj55wchKHiS0XPetpwy9ys=
            -----END ENCRYPTED PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBAJdo7OI/mUCdriYVm1IvJrqUGkLZSG9CG2jJ10OGP3IOwP2wcpli0dhX+qSKIpZS+WsQ93gbCmIHpmUTxtD9po= fixture",
        passphrase = PASSPHRASE
    )

    private val P8_RSA_PASS = Fixture(
        name = "p8_rsa_pass",
        privateKey = """
            -----BEGIN ENCRYPTED PRIVATE KEY-----
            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
            rCI+G8UjEw/80KU/bF4xWcA=
            -----END ENCRYPTED PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ssh-rsa AAAAB3NzaC1yc2EAAAADAQABAAABAQCKLTrZXXC0kWBMMbEgiWo1TMTOTM+/Sc9lW/bW6yL84ZQkJ93av8gksUyDS7f6g8yJZ36oAF3XHAQFG7N71UeJGNMHvU5u+sRJX/JzMEE54WIwci5fSniW7fhO1hzI1rX7zNhsq63dakiKU2b3yEWMy6fj16bmEEOqIHdJElfqaDorQjeUxooWkzFJ6+vfhPDisDUANAjFiol+WZS5pYaTzRu5wsLccqGBmzfy4kptMTvkIVWtF5NTRaG4J1NLowSW/KPls1m+QxqDukH8ECV7jqrR5py1SEoFBSHsnlsyR9Vc2WTwlFDjJQkUM6RDkpsyhPJYe4iiZhZAuDN+WHt5 fixture",
        passphrase = PASSPHRASE
    )

    private val PEM_ECDSA = Fixture(
        name = "pem_ecdsa",
        privateKey = """
            -----BEGIN EC PRIVATE KEY-----
            MHcCAQEEIIOz/pJ/+b0nj5lwhkKxlpVuDgzipqw8ikP3gC83euIMoAoGCCqGSM49
            AwEHoUQDQgAETWviZtEnosO8mlHk7Od9sw6Tnmq80VrgAppc/eNbrZBsxHZj7Fam
            riy8YCF9uR6U11I2EpCkyHUGY6V+qbUbtA==
            -----END EC PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBE1r4mbRJ6LDvJpR5OznfbMOk55qvNFa4AKaXP3jW62QbMR2Y+xWpq4svGAhfbkelNdSNhKQpMh1BmOlfqm1G7Q= fixture",
        passphrase = null
    )

    private val PEM_ECDSA_PASS = Fixture(
        name = "pem_ecdsa_pass",
        privateKey = """
            -----BEGIN EC PRIVATE KEY-----
            Proc-Type: 4,ENCRYPTED
            DEK-Info: AES-128-CBC,5903F74087AC092151B2C4DD4646D419
            
            V4iSYByFTc5zM7KbmHiIFeVHFRWnqAuiokJxpp/lsQwzssCH/bD809171f9Iv6bq
            DLV5LJfVG6mIIaWld037Sx6lE+6RoSrbiP88sdIHnZUmJtMk55nAKRruQkVYbwxF
            xlGLalkhmR/Pf6XEY5JmqN7B4cEDfoJm72ulrx9Ts4s=
            -----END EC PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBE3TagHScXv63/KYSXUYLHEN7iAQlgxNSlfxyOYAtt6TI1omOIVtQt8R8sVZPhzPxVNChojcSgcrgorYrM3HKgE= fixture",
        passphrase = PASSPHRASE
    )

    private val PEM_RSA = Fixture(
        name = "pem_rsa",
        privateKey = """
            -----BEGIN RSA PRIVATE KEY-----
            MIIEowIBAAKCAQEA3yVhVmh+FObMebN6BN4aoSSIxrECRMGGbKayD17GoNrO12sX
            kRrQKn1TYAM1UUXpdTRcWQslA8B84BPVdyqa+8v1CqCIHFbvhUnPVpHuSfb4eF5k
            RrDzFgHdXDhyEEXzSxh2Xol4btPRB3Gx24G3RaKCzR/PhEfAB8EVe1kIecxS1ZUV
            zNTh7fSey+k0iZMSQAKr0tFzVtWuys+toFu6evv3c3sI8UKJtdnEPkCzCkdFuPsV
            M6uR0jYH4m2bZ8LSDOOfcOK2lw9QIgVXj63Fj+oamJuYwY0DFqG37VdBsoMpRkgJ
            O6aCNW64CYs8ZPjm1Gwy/kTHEz2R1FhrIvK3/wIDAQABAoIBAARgkv32+DxWzenL
            29fHcoCqLtdK8daj0uTNupz9HHSWoUuLfUlvXAXGRh9hEfZ8hPFHXT4UOQCKpZc4
            I8RC2pQh95ixp7E/i8kLXhz0laWgybhv+eKWzaD/xYTQPxsEicvh5OyH5b08qIl2
            uvyfrL5BN5ItXXQV3jptoos0Jsk4NLz/QAqxbkXDdCjdGKSz621mFt1ssKQLUa0O
            E0gxzSYGuMpUdaElwaXwvuAX3PhAbyuiwzSym4IQ+k94u71OR/qFXrfeBNMP2/Bc
            Zm3hULyYxabexfE7RN3NRTmxjCFseXjnQ6Ecj9KJS0gCJ3ahxiw63a3oXbIcQmk0
            XSMERW0CgYEA9ZTBFVH5PxyYhZaGYLFtC6wxQJSAOYSLvnp8VlT/xDsUF8b7PWZp
            lq/ZjV1Xw+SKIRROSiNAQ7c5VHjzijlBKI99acCV5NO59qCcS244DQMtxkz6f+fm
            zTs81LVMeEAT7ugLK5/UZiwGh5SLEgX56aeEBoJQfWRm+hIjtUZOfy0CgYEA6Jz1
            tXLtw48z54PySSKQx9syLtuLWhKSFJLDQ0v4fP1GnO5in2PovpL6Ia4ZVXKtOmF1
            Si/8+bUmJw6Gn8CuTZGA5Eu8qbiomC5ELkWlRG1XBV1d80Bj30QqAgXOdEUiSLbz
            OeKkpswS8X5zBklV0aYcDO2yHfKNXIgUxBPjb1sCgYEA43tmm7wyOE7hzaTQVxMj
            IpPfj6W/XQg1djz5nfLgdMIQ67GLGqYaGtZLnFIhsTiq5tdraetbZR59AY2Ecr50
            aAD6uBIIB05EzXqbLJgtXYhbR3wY8pA60FMWFybVbfJVRJE3f7JuyjHv3nkvlYNp
            qxFcD7d4nZ56cRyKbSlyHwUCgYB2UTgttiq4OQPms9euWZWZAqaQ7P0BsMZ7Dneh
            qGfZc57SPfMOLex52xq9vOeH7g+szVuyg5xCi2C/pwTVB1XhgKw180wgbBvdZFMr
            0iMRHiiQQwCBtXPXYb2YT8nGnE+m+t/WxrCHYvATxATP4sdzHvHPpavezbwXn+Qo
            JBGgVwKBgDMMw4wlg6zZDPgfrXLph1C7Oe+QQxqaVIhM5Wv2/qYTs7HUiJdx4x1W
            uwB0agrwbY3kzw9UzrfnXuyKAP96BmlB/gyCJFToPeYfn4f3UacApLNXoA1wcvAc
            1k8EyxBp5Hub4GOz+zhHj+YC5K/9/aY0V3czYZgO3hnU2aAxHR5U
            -----END RSA PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ssh-rsa AAAAB3NzaC1yc2EAAAADAQABAAABAQDfJWFWaH4U5sx5s3oE3hqhJIjGsQJEwYZsprIPXsag2s7XaxeRGtAqfVNgAzVRRel1NFxZCyUDwHzgE9V3Kpr7y/UKoIgcVu+FSc9Wke5J9vh4XmRGsPMWAd1cOHIQRfNLGHZeiXhu09EHcbHbgbdFooLNH8+ER8AHwRV7WQh5zFLVlRXM1OHt9J7L6TSJkxJAAqvS0XNW1a7Kz62gW7p6+/dzewjxQom12cQ+QLMKR0W4+xUzq5HSNgfibZtnwtIM459w4raXD1AiBVePrcWP6hqYm5jBjQMWobftV0GygylGSAk7poI1brgJizxk+ObUbDL+RMcTPZHUWGsi8rf/ fixture",
        passphrase = null
    )

    private val PEM_RSA_PASS = Fixture(
        name = "pem_rsa_pass",
        privateKey = """
            -----BEGIN RSA PRIVATE KEY-----
            Proc-Type: 4,ENCRYPTED
            DEK-Info: AES-128-CBC,EF1C4399D3C5B453FE16EC6937B2D182
            
            fQ/MNt+VC4j9aRloD12U37Bx9O6qf95Pe80Q979GRMroO+B0rXBpIMQTf7t5S2ab
            EqsqeDMxd6dU62n6RohgHuDxx1D9fig33NKp1hyPChQVYpmWusTS89/J20kfCtPb
            83rN3GWllyB6Yrbitw1M+4RB5vRx/hYTBuQHqvKu+jqFJfvGhvyyfNgcV13TlhA+
            /NiezBgHEIzFmLI0uyXkqGy62QDpHSJ9YUG9JKSKfmvBG0ioyOuh7Ngp7xXCv9CU
            bp1Pic9v4zEJEwtFTt1R0WodoMFrjLekUgaAJI+oG1qqhxYDslUznwnr7gkbTRSU
            o/ib6jLYh2euo9JhPCdH8ZnmcBkVpYSunrDi7VQ7X51R1GOe1v3DIB/9imrQdlnl
            +jWLqGf/+hqSb9YLwOQUCPcRwl1/wLKxxsBfRVFB5QuBy0ajPQxZwoWvDhKDr0bL
            nyiu2CkqMIiHMZ+CKsgKkI0oaSe2oB4+6qJScQJe1/0leLsPtgEwoj+qgWz2FF2v
            hj/BRlpXiXSskM81Rkl+NxyQp75PIhi5Z+9BhPNV+Q9uvvzJpdpiD6JXBbHTKq+c
            ViAU+c0T7w4MPJRZkMcwCaExFJiCiWx5rdnZRC79Rs0oViWyHuRdBOXh6V+0r1LA
            PdMAEPYiEmPMb28cMIN3oGkZ7YQaDSUhxxQLw571UHag0yExWasLXlpFYlqR96pz
            vWKQCnnM0+QUPp8gWYuwuKKHPPP71YriPE5qOllJoXbzXSKSXkSEkD+mhkiFKCGJ
            E4voqQc3HOXL+/sib9wzVhxFizR7cfQVitHfWGnAtqxow9I1xrD8suXnPUzrRJZJ
            7ZhZOlKhfJftz1Oalboj46SJtqmZIe8I9RGt76YlS8HT1GA9Qm4npADUn4Owl82e
            2pRlI6Z8CpwnNrznfw7+yxtuZF0DzCX1+ydf+hu2rtRJ1EmSzWoGF4n4Vq0Rd2fj
            J20J5ubX4zXvDB5ITeVf9yxCbcuOlYPgsCN1lOHP5NTQnu49fNXJ4foFVYHTQyyx
            WAMMb4WIYoHbzVhnM0pjQOUPTpbzhvgRoiUcpWNiwLb2cXdgkaUbWMnx3NmBwPJg
            BigExs5owUOW9N5o6vABZt9d5gxfTvNPgNyy0HIzidowEe69x1mGqrgKOzqjNsHN
            ST9BCGmmP/6jRA9XuDTek003qMzxU3fgQXzjmtvUaqEvAKiyDPHa3YYuq4Gx2byh
            QoZYaP19Y76oRvli4nDbSv0iklLmernJ2ZOr2QtI68O4VV5AG6cdZ+FPSdzPdM7A
            aNgz9HS7PfJIB7ecL/OHkt9zRxzB3K0aKMcwYs68UQeeWpB7bvYu2xKN9fSuspJX
            pIp7nqgNzzcc0XE+nw1YtihlkyLHjClGvDFJIKn7idTlCUP0q1n6nVjH9uprChbh
            6gfZ0fPIafPYU4AB3FM/G84sWOijFN3O3CNTR3cSEkRLJw26M80GYv6e7iGZSD51
            fZmbkH/sN6qBXT8loqV0Caln99V9p6Gzbe0IBVWsSKB5A4HVphId8UnIe61HGe0L
            To5ugS+P39HrZbcBC+kARegIrI7kgCVRA5WCaJnCWbjw61yVkKxltmz96TuudeNZ
            -----END RSA PRIVATE KEY-----
        """.trimIndent(),
        publicKey = "ssh-rsa AAAAB3NzaC1yc2EAAAADAQABAAABAQDg5jxH6QU6ukD2DHOfVsnqFQPtlwM2RwuZoNxP55VbvU82wYUACHeKsUQ41xBgfJttl33rYu6wvi+1mvoEh+GK4RSiOhJoVoa8+9yNvrovdWhI1GqlqAcOKPmJGmNqtmIHtsdTH1H/e0Oxtv34RPUzlWEnAVPt2KYZpXML8x3l27MUydKNtgq96wJlBPVJ3sHOPqc+vfSrhxIXzZh8XTdeOBeqMkOGHmsLk0EbXGHpnCj+EuB3KEN9NGz27TKHmI0zEicdSWDMfkqRUeliKwg9thdAE+19Vn9IT0dgShOtsTiS3Z4A0LZ5HHBRZZLfuotiFqPd9aPepnx8EdgiC8/3 fixture",
        passphrase = PASSPHRASE
    )

    val all: List<Fixture> = listOf(OSSH_ECDSA, OSSH_ECDSA_PASS, OSSH_ED25519, OSSH_ED25519_PASS, OSSH_RSA, OSSH_RSA_PASS, P8_ECDSA_PASS, P8_RSA_PASS, PEM_ECDSA, PEM_ECDSA_PASS, PEM_RSA, PEM_RSA_PASS)
}
